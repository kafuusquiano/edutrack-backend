package com.edutrack.modules.auth.service;

import com.edutrack.shared.incidencias.TipoIncidencia;
import com.edutrack.shared.incidencias.Incidencias;
import com.edutrack.modules.usuario.service.InvitacionService;
import com.edutrack.shared.exception.BadRequestException;
import com.edutrack.shared.exception.DemasiadasSolicitudesException;
import java.time.Duration;
import com.edutrack.security.VerificadorCodigos;
import com.edutrack.security.LimitadorIntentos;
import com.edutrack.shared.util.IpCliente;
import com.edutrack.shared.service.EmailService;
import com.edutrack.modules.auth.dto.*;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.api.EmpresaApi;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.api.CodigoVerificacionApi;
import com.edutrack.modules.usuario.api.UsuarioApi;
import com.edutrack.security.ControlAcceso;
import com.edutrack.security.jwt.JwtUtils;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UsuarioApi            usuarioApi;
    private final CodigoVerificacionApi codigoApi;
    private final PasswordEncoder              passwordEncoder;
    private final JwtUtils                     jwtUtils;
    private final AuthenticationManager        authenticationManager;
    private final EmailService                 emailService;
    private final Incidencias                  incidencias;
    private final EmpresaApi            empresaApi;
    private final InstitucionService           institucionService;
    private final ControlAcceso                controlAcceso;
    private final LimitadorIntentos            limitador;
    private final VerificadorCodigos           verificador;
    private final CuentasPendientes            cuentasPendientes;

    // Límites anti fuerza bruta y anti abuso de correos (ver LimitadorIntentos)
    private static final Duration QUINCE_MIN = Duration.ofMinutes(15);
    private static final Duration UNA_HORA   = Duration.ofHours(1);
    private static final int FALLOS_LOGIN_POR_EMAIL = 5;
    private static final int FALLOS_LOGIN_POR_IP    = 20;
    private static final int REGISTROS_POR_IP       = 5;
    private static final int CODIGOS_POR_EMAIL      = 5;
    private static final int RECUPERACIONES_POR_IP  = 10;

    @Value("${google.client-id}")
    private String googleClientId;

    private static final String TIPO_RECUPERAR       = "RECUPERAR_PASSWORD";
    private static final String TIPO_VERIFICAR_EMAIL = "VERIFICAR_EMAIL";
    private static final String TIPO_2FA             = "DOS_FACTORES";

    // ─── Login ───────────────────────────────────────────────────────────────

    @Transactional
    public AuthResponse login(LoginRequest request) {
        String email = normalizar(request.getEmail());
        String claveEmail = "login:email:" + email;
        String claveIp    = "login:ip:" + IpCliente.actual();
        // Se cuentan los FALLOS: por cuenta (protege a la víctima) y por IP (frena a quien prueba muchas cuentas)
        limitador.comprobar(claveEmail, FALLOS_LOGIN_POR_EMAIL, QUINCE_MIN,
                "Demasiados intentos fallidos. Espera 15 minutos o recupera tu contraseña.");
        limitador.comprobar(claveIp, FALLOS_LOGIN_POR_IP, QUINCE_MIN,
                "Demasiados intentos fallidos desde tu red. Espera 15 minutos.");

        Usuario usuario = usuarioApi.findByEmail(email).orElse(null);
        if (usuario == null || !passwordEncoder.matches(request.getPassword(), usuario.getPassword())) {
            limitador.registrar(claveEmail);
            limitador.registrar(claveIp);
            throw new BadRequestException("Credenciales incorrectas");
        }
        limitador.limpiar(claveEmail);
        log.debug("Login con contraseña correcta: usuario {}", usuario.getId());

        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new BadRequestException("Tu cuenta está desactivada. Contacta a tu institución o empresa.");
        }

        if (!Boolean.TRUE.equals(institucionService.getById(usuario.getInstitucionId()).getActiva())) {
            throw new BadRequestException("La institución no está activa");
        }

        // Verificar que el email esté confirmado
        if (!usuario.getEmailVerificado()) {
            // Reenviar código de verificación
            enviarCodigoVerificacionEmail(usuario.getEmail());
            throw new BadRequestException("EMAIL_NO_VERIFICADO");
        }

        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    email, request.getPassword()));
        } catch (Exception e) {
            throw new BadRequestException("Credenciales incorrectas");
        }

        // Si tiene 2FA activo → enviar código y responder con señal
        if (Boolean.TRUE.equals(usuario.getDosFactores())) {
            enviarCodigo2FA(usuario.getEmail());
            // Retornar respuesta especial indicando que falta el 2FA
            return AuthResponse.builder()
                    .requiere2FA(true)
                    .emailPendiente2FA(usuario.getEmail())
                    .build();
        }

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        log.info("Login exitoso: usuario {}", usuario.getId());
        return buildResponse(token, usuario);
    }

    // ─── Verificar código 2FA ─────────────────────────────────────────────────

    @Transactional
    public AuthResponse verificar2FA(String email, String codigo) {
        email = normalizar(email);
        verificador.validarYConsumir(email, TIPO_2FA, codigo, "Inicia sesión nuevamente.");

        Usuario usuario = usuarioApi.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        log.info("2FA verificado: usuario {}", usuario.getId());
        return buildResponse(token, usuario);
    }

    // ─── Register ────────────────────────────────────────────────────────────

    @Transactional
    public void register(RegisterRequest request) {
        limitador.verificar("registro:ip:" + IpCliente.actual(), REGISTROS_POR_IP, UNA_HORA,
                "Demasiados registros desde tu red. Inténtalo de nuevo en una hora.");
        verificarRolRegistrable(request.getRol());
        String email = normalizar(request.getEmail());

        Usuario existente = usuarioApi.findByEmail(email).orElse(null);
        if (existente != null) {
            if (CuentasPendientes.sinVerificar(existente)) {
                // Nunca se verificó: quizá la creó otra persona con este email. Se reemplaza por la nueva.
                cuentasPendientes.eliminar(existente);
            } else if (InvitacionService.esPendiente(existente)) {
                throw new BadRequestException("Tienes una invitación pendiente: actívala con el código que te enviamos por correo.");
            } else {
                throw new BadRequestException("El correo ya está registrado");
            }
        }

        // Sin sesión no hay institución en contexto: se asigna explícitamente
        Institucion institucion = institucionService.resolverParaRegistro(request.getCodigoInstitucion());

        Usuario usuario = Usuario.builder()
                .nombre(request.getNombre())
                .email(email)
                .password(passwordEncoder.encode(request.getPassword()))
                .rol(request.getRol())
                .carrera(request.getCarrera())
                .ciclo(request.getCiclo())
                .ruc(request.getRuc())
                .sector(request.getSector())
                .activo(true)
                .emailVerificado(false)
                .dosFactores(false)
                .proveedor("LOCAL")
                .build();
        usuario.setInstitucionId(institucion.getId());
        usuarioApi.save(usuario);

        if (request.getRol() == Rol.EMPRESA) {
            Empresa empresa = Empresa.builder()
                    .nombre(request.getNombre())
                    .ruc(request.getRuc())
                    .sector(request.getSector())
                    .activa(true)
                    .build();
            empresa.setInstitucionId(institucion.getId());
            // Quien registra la empresa queda como su administrador
            usuario.setEmpresa(empresaApi.save(empresa));
            usuarioApi.save(usuario);
        }

        // Enviar código de verificación de email
        enviarCodigoVerificacionEmail(usuario.getEmail());
        log.info("Usuario registrado, pendiente de verificación: id {}", usuario.getId());
    }

    // ─── Verificar email post-registro ────────────────────────────────────────

    @Transactional
    public AuthResponse verificarEmail(String email, String codigo) {
        email = normalizar(email);
        verificador.validarYConsumir(email, TIPO_VERIFICAR_EMAIL, codigo, "Solicita uno nuevo.");

        Usuario usuario = usuarioApi.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        usuario.setEmailVerificado(true);
        usuarioApi.save(usuario);

        enviarBienvenidaAsync(usuario.getEmail(), usuario.getNombre(),
                              usuario.getRol().name());

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        log.info("Email verificado: usuario {}", usuario.getId());
        return buildResponse(token, usuario);
    }

    // ─── Reenviar código de verificación de email ─────────────────────────────

    @Transactional
    public void reenviarVerificacionEmail(String email) {
        limitador.verificar("reenvio:ip:" + IpCliente.actual(), RECUPERACIONES_POR_IP, UNA_HORA,
                "Demasiadas solicitudes desde tu red. Inténtalo de nuevo en una hora.");
        // Respuesta neutra: no revela si el email existe ni si ya está verificado
        usuarioApi.findByEmail(normalizar(email))
                .filter(CuentasPendientes::sinVerificar)
                .filter(u -> puedeRecibirCodigo(u.getEmail()))
                .ifPresent(u -> enviarCodigoVerificacionEmail(u.getEmail()));
    }

    // ─── Google OAuth ─────────────────────────────────────────────────────────

    @Transactional
    public AuthResponse loginConGoogle(String idToken, String codigoInstitucion) {
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), new GsonFactory())
                .setAudience(List.of(googleClientId))
                .build();

        GoogleIdToken googleToken;
        try {
            googleToken = verifier.verify(idToken);
        } catch (java.io.IOException e) {
            // No se pudo contactar con Google (red, certificados): fallo del sistema, no del usuario.
            // Al usuario se le muestra el mismo mensaje de siempre; el dueño de la plataforma recibe el aviso
            incidencias.registrar(TipoIncidencia.LOGIN_GOOGLE_FALLIDO, "inicio de sesión con Google",
                    "LOGIN_GOOGLE|" + Incidencias.causa(e), e, java.util.Map.of());
            throw new BadRequestException("Token de Google inválido");
        } catch (Exception e) {
            throw new BadRequestException("Token de Google inválido");
        }
        if (googleToken == null) throw new BadRequestException("Token de Google inválido o expirado");

        GoogleIdToken.Payload payload = googleToken.getPayload();
        String email      = payload.getEmail();
        String nombre     = (String) payload.get("name");
        String fotoPerfil = (String) payload.get("picture");

        log.debug("Login con Google");

        // Verificar si ya existe
        boolean esNuevo = !usuarioApi.existsByEmail(email);

        Usuario usuario = usuarioApi.findByEmail(email)
                .orElseGet(() -> {
                    // Usuario nuevo via Google — SIN rol definido aún
                    Usuario nuevo = Usuario.builder()
                            .nombre(nombre != null ? nombre : email)
                            .email(email)
                            .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                            .rol(null)               // sin rol hasta que complete perfil
                            .fotoPerfil(fotoPerfil)
                            .activo(true)
                            .emailVerificado(true)   // Google ya verificó el email
                            .dosFactores(false)
                            .proveedor("GOOGLE")
                            .build();
                    nuevo.setInstitucionId(
                            institucionService.resolverParaRegistro(codigoInstitucion).getId());
                    return usuarioApi.save(nuevo);
                });

        // Mismas comprobaciones de estado que el login con contraseña
        if (InvitacionService.esPendiente(usuario)) {
            throw new BadRequestException("Tienes una invitación pendiente: actívala con el código que te enviamos por correo.");
        }
        if (!Boolean.TRUE.equals(usuario.getActivo())) {
            throw new BadRequestException("Tu cuenta está desactivada. Contacta a tu institución o empresa.");
        }
        if (!Boolean.TRUE.equals(institucionService.getById(usuario.getInstitucionId()).getActiva())) {
            throw new BadRequestException("La institución no está activa");
        }
        if (!Boolean.TRUE.equals(usuario.getEmailVerificado())) {
            // Se registró con contraseña y no verificó, pero Google ya confirma que el email es suyo
            usuario.setEmailVerificado(true);
            usuarioApi.save(usuario);
        }

        // Actualizar foto si cambió
        if (fotoPerfil != null && !fotoPerfil.equals(usuario.getFotoPerfil())) {
            usuario.setFotoPerfil(fotoPerfil);
            usuarioApi.save(usuario);
        }

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());

        AuthResponse response = buildResponse(token, usuario);
        // Indicar al frontend si debe completar el perfil
        response.setPerfilIncompleto(usuario.getRol() == null);
        response.setEsNuevo(esNuevo);

        log.info("Login con Google: usuario {} (nuevo={})", usuario.getId(), esNuevo);
        return response;
    }

    // ─── Completar perfil Google (elegir rol + campos) ────────────────────────

    @Transactional
    public AuthResponse completarPerfilGoogle(Long usuarioId, CompletarPerfilRequest request) {
        // Solo el propio usuario (con el token recibido al entrar con Google) completa su perfil
        controlAcceso.verificarMismoUsuario(usuarioId);
        verificarRolRegistrable(request.getRol());

        Usuario usuario = usuarioApi.findById(usuarioId)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));

        if (usuario.getRol() != null) {
            throw new BadRequestException("El perfil ya fue completado");
        }

        usuario.setRol(request.getRol());
        usuario.setCarrera(request.getCarrera());
        usuario.setCiclo(request.getCiclo());
        usuario.setRuc(request.getRuc());
        usuario.setSector(request.getSector());
        usuarioApi.save(usuario);

        if (request.getRol() == Rol.EMPRESA) {
            Empresa empresa = Empresa.builder()
                    .nombre(usuario.getNombre())
                    .ruc(request.getRuc())
                    .sector(request.getSector())
                    .activa(true)
                    .build();
            empresa.setInstitucionId(usuario.getInstitucionId());
            usuario.setEmpresa(empresaApi.save(empresa));
            usuarioApi.save(usuario);
        }

        enviarBienvenidaAsync(usuario.getEmail(), usuario.getNombre(),
                              usuario.getRol().name());

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        return buildResponse(token, usuario);
    }

    // ─── Activar cuenta invitada ──────────────────────────────────────────────

    @Transactional
    public AuthResponse activarInvitacion(ActivarInvitacionRequest req) {
        String email = normalizar(req.getEmail());
        verificador.validarYConsumir(email, InvitacionService.TIPO_INVITACION, req.getCodigo(),
                "Pide que te inviten de nuevo.");

        Usuario usuario = usuarioApi.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        if (!InvitacionService.esPendiente(usuario)) {
            throw new BadRequestException("Esta cuenta ya fue activada");
        }

        usuario.setPassword(passwordEncoder.encode(req.getPassword()));
        usuario.setPasswordCambiadoEn(LocalDateTime.now());
        usuario.setActivo(true);
        usuario.setEmailVerificado(true);
        usuarioApi.save(usuario);

        enviarBienvenidaAsync(usuario.getEmail(), usuario.getNombre(), usuario.getRol().name());
        log.info("Cuenta invitada activada: usuario {}", usuario.getId());
        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        return buildResponse(token, usuario);
    }

    // ─── Me ──────────────────────────────────────────────────────────────────

    public AuthResponse.UserInfo getMe(String email) {
        Usuario u = usuarioApi.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        return toUserInfo(u);
    }

    // ─── Recuperar contraseña ─────────────────────────────────────────────────

    @Transactional
    public void solicitarRecuperacion(String email) {
        limitador.verificar("recuperacion:ip:" + IpCliente.actual(), RECUPERACIONES_POR_IP, UNA_HORA,
                "Demasiadas solicitudes desde tu red. Inténtalo de nuevo en una hora.");
        // Respuesta neutra: no revela si el email tiene cuenta (el controller responde siempre lo mismo)
        Usuario usuario = usuarioApi.findByEmail(normalizar(email)).orElse(null);
        if (usuario == null || !Boolean.TRUE.equals(usuario.getActivo())) return;

        String destino = usuario.getEmail();
        // Superado el límite no se envía nada, pero se responde igual: un 429 delataría que la cuenta existe
        if (!puedeRecibirCodigo(destino)) return;
        limitarEnvioCodigos(destino);
        codigoApi.invalidarCodigos(destino, TIPO_RECUPERAR);
        String codigo = generarCodigo();
        codigoApi.save(CodigoVerificacion.builder()
                .email(destino).codigo(codigo).tipo(TIPO_RECUPERAR)
                .usado(false).expiraEn(LocalDateTime.now().plusMinutes(10)).build());

        enviarCodigoRecuperacionAsync(destino, codigo);
        log.info("Código de recuperación enviado: usuario {}", usuario.getId());
    }

    @Transactional
    public void confirmarRecuperacion(ConfirmarRecuperacionRequest req) {
        if (!req.getNuevaPassword().equals(req.getConfirmarPassword())) {
            throw new BadRequestException("Las contraseñas no coinciden");
        }
        String email = normalizar(req.getEmail());
        verificador.validarYConsumir(email, TIPO_RECUPERAR, req.getCodigo(), "Solicita uno nuevo.");

        Usuario u = usuarioApi.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Código inválido o expirado. Solicita uno nuevo."));
        u.setPassword(passwordEncoder.encode(req.getNuevaPassword()));
        // Cierra todas las sesiones abiertas (incluida la de quien pudo haber robado la cuenta)
        u.setPasswordCambiadoEn(LocalDateTime.now());
        usuarioApi.save(u);

        enviarPasswordCambiadoAsync(u.getEmail(), u.getNombre());
    }

    // ─── Helpers privados ─────────────────────────────────────────────────────

    private void enviarCodigoVerificacionEmail(String email) {
        limitarEnvioCodigos(email);
        codigoApi.invalidarCodigos(email, TIPO_VERIFICAR_EMAIL);
        String codigo = generarCodigo();
        codigoApi.save(CodigoVerificacion.builder()
                .email(email).codigo(codigo).tipo(TIPO_VERIFICAR_EMAIL)
                .usado(false).expiraEn(LocalDateTime.now().plusMinutes(15)).build());
        enviarVerificacionEmailAsync(email, codigo);
    }

    private void enviarCodigo2FA(String email) {
        limitarEnvioCodigos(email);
        codigoApi.invalidarCodigos(email, TIPO_2FA);
        String codigo = generarCodigo();
        codigoApi.save(CodigoVerificacion.builder()
                .email(email).codigo(codigo).tipo(TIPO_2FA)
                .usado(false).expiraEn(LocalDateTime.now().plusMinutes(10)).build());
        enviar2FAAsync(email, codigo);
    }

    // Coordinadores (y futuros administradores) no se auto-registran: acceden a datos personales de terceros
    private void verificarRolRegistrable(Rol rol) {
        if (rol != Rol.ESTUDIANTE && rol != Rol.EMPRESA) {
            throw new BadRequestException("Solo puedes registrarte como estudiante o empresa");
        }
    }

    // Un mismo buzón no recibe más de 5 códigos por hora (evita inundarlo y agotar el cupo de envíos)
    private void limitarEnvioCodigos(String email) {
        limitador.verificar("codigos:email:" + email, CODIGOS_POR_EMAIL, UNA_HORA,
                "Ya enviamos varios códigos a este correo. Espera una hora antes de pedir otro.");
    }

    private boolean puedeRecibirCodigo(String email) {
        try {
            limitador.comprobar("codigos:email:" + email, CODIGOS_POR_EMAIL, UNA_HORA, "");
            return true;
        } catch (DemasiadasSolicitudesException e) {
            return false;
        }
    }

    private static String normalizar(String email) {
        return email == null ? "" : email.trim().toLowerCase();
    }

    private String generarCodigo() {
        return String.format("%06d", new SecureRandom().nextInt(1_000_000));
    }

    // ─── Correos (EmailService los envía en segundo plano; aquí solo se registra el fallo) ───

    protected void enviarBienvenidaAsync(String email, String nombre, String rol) {
        try { emailService.enviarBienvenida(email, nombre, rol); }
        catch (Exception e) { log.warn("No se pudo enviar bienvenida: {}", e.getMessage()); }
    }

    protected void enviarVerificacionEmailAsync(String email, String codigo) {
        // Plantilla "Activa tu cuenta" (antes usaba por error la de cambio de contraseña)
        try { emailService.enviarVerificacionEmail(email, codigo); }
        catch (Exception e) { log.warn("No se pudo enviar verificación: {}", e.getMessage()); }
    }

    protected void enviar2FAAsync(String email, String codigo) {
        try { emailService.enviarCodigo2FA(email, codigo); }
        catch (Exception e) { log.warn("No se pudo enviar 2FA: {}", e.getMessage()); }
    }

    protected void enviarCodigoRecuperacionAsync(String email, String codigo) {
        try { emailService.enviarCodigoRecuperacion(email, codigo); }
        catch (Exception e) { log.warn("No se pudo enviar recuperación: {}", e.getMessage()); }
    }

    protected void enviarPasswordCambiadoAsync(String email, String nombre) {
        try { emailService.enviarPasswordCambiado(email, nombre); }
        catch (Exception e) { log.warn("No se pudo enviar confirmación: {}", e.getMessage()); }
    }

    // ─── Mappers ──────────────────────────────────────────────────────────────

    private AuthResponse buildResponse(String token, Usuario u) {
        return AuthResponse.builder().token(token).user(toUserInfo(u)).build();
    }

    private AuthResponse.UserInfo toUserInfo(Usuario u) {
        Institucion institucion = institucionService.getById(u.getInstitucionId());
        return AuthResponse.UserInfo.builder()
                .id(u.getId())
                .nombre(u.getNombre())
                .email(u.getEmail())
                .rol(u.getRol())
                .carrera(u.getCarrera())
                .ciclo(u.getCiclo())
                .ruc(u.getRuc())
                .sector(u.getSector())
                .fotoPerfil(u.getFotoPerfil())
                .creadoEn(u.getCreadoEn())
                .dosFactores(u.getDosFactores())
                .emailVerificado(u.getEmailVerificado())
                .institucionId(institucion.getId())
                .institucionNombre(institucion.getNombre())
                .horasRequeridas(institucion.getHorasRequeridas())
                .build();
    }
}