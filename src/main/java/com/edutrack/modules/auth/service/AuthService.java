package com.edutrack.modules.auth.service;

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.service.EmailService;
import com.edutrack.modules.auth.dto.*;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.CodigoVerificacionRepository;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.security.ControlAcceso;
import com.edutrack.security.jwt.JwtUtils;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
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

    private final UsuarioRepository            usuarioRepository;
    private final CodigoVerificacionRepository codigoRepo;
    private final PasswordEncoder              passwordEncoder;
    private final JwtUtils                     jwtUtils;
    private final AuthenticationManager        authenticationManager;
    private final EmailService                 emailService;
    private final EmpresaRepository            empresaRepository;
    private final InstitucionService           institucionService;
    private final ControlAcceso                controlAcceso;

    @Value("${google.client-id}")
    private String googleClientId;

    private static final String TIPO_RECUPERAR       = "RECUPERAR_PASSWORD";
    private static final String TIPO_VERIFICAR_EMAIL = "VERIFICAR_EMAIL";
    private static final String TIPO_2FA             = "DOS_FACTORES";

    // ─── Login ───────────────────────────────────────────────────────────────

    @Transactional
    public AuthResponse login(LoginRequest request) {
        log.info("=== LOGIN ATTEMPT: {} ===", request.getEmail());

        Usuario usuario = usuarioRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadRequestException("Credenciales incorrectas"));

        boolean passwordOk = passwordEncoder.matches(request.getPassword(), usuario.getPassword());
        if (!passwordOk) throw new BadRequestException("Credenciales incorrectas");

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
                    request.getEmail(), request.getPassword()));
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
        log.info("Login exitoso: {}", usuario.getEmail());
        return buildResponse(token, usuario);
    }

    // ─── Verificar código 2FA ─────────────────────────────────────────────────

    @Transactional
    public AuthResponse verificar2FA(String email, String codigo) {
        CodigoVerificacion cv = codigoRepo
                .findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(email, TIPO_2FA)
                .orElseThrow(() -> new BadRequestException(
                        "Código inválido o expirado. Inicia sesión nuevamente."));

        if (LocalDateTime.now().isAfter(cv.getExpiraEn())) {
            throw new BadRequestException("El código ha expirado. Inicia sesión nuevamente.");
        }
        if (!cv.getCodigo().equals(codigo)) {
            throw new BadRequestException("Código incorrecto");
        }

        cv.setUsado(true);
        codigoRepo.save(cv);

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        log.info("2FA verificado exitosamente: {}", email);
        return buildResponse(token, usuario);
    }

    // ─── Register ────────────────────────────────────────────────────────────

    @Transactional
    public void register(RegisterRequest request) {
        if (usuarioRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("El correo ya está registrado");
        }

        verificarRolRegistrable(request.getRol());

        // Sin sesión no hay institución en contexto: se asigna explícitamente
        Institucion institucion = institucionService.resolverParaRegistro(request.getCodigoInstitucion());

        Usuario usuario = Usuario.builder()
                .nombre(request.getNombre())
                .email(request.getEmail())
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
        usuarioRepository.save(usuario);

        if (request.getRol() == Rol.EMPRESA) {
            Empresa empresa = Empresa.builder()
                    .nombre(request.getNombre())
                    .ruc(request.getRuc())
                    .sector(request.getSector())
                    .activa(true)
                    .build();
            empresa.setInstitucionId(institucion.getId());
            // Quien registra la empresa queda como su administrador
            usuario.setEmpresa(empresaRepository.save(empresa));
            usuarioRepository.save(usuario);
        }

        // Enviar código de verificación de email
        enviarCodigoVerificacionEmail(usuario.getEmail());
        log.info("Usuario registrado, pendiente verificación: {}", usuario.getEmail());
    }

    // ─── Verificar email post-registro ────────────────────────────────────────

    @Transactional
    public AuthResponse verificarEmail(String email, String codigo) {
        CodigoVerificacion cv = codigoRepo
                .findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(email, TIPO_VERIFICAR_EMAIL)
                .orElseThrow(() -> new BadRequestException(
                        "Código inválido. Solicita uno nuevo."));

        if (LocalDateTime.now().isAfter(cv.getExpiraEn())) {
            throw new BadRequestException("El código ha expirado. Solicita uno nuevo.");
        }
        if (!cv.getCodigo().equals(codigo)) {
            throw new BadRequestException("Código incorrecto");
        }

        cv.setUsado(true);
        codigoRepo.save(cv);

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        usuario.setEmailVerificado(true);
        usuarioRepository.save(usuario);

        enviarBienvenidaAsync(usuario.getEmail(), usuario.getNombre(),
                              usuario.getRol().name());

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        log.info("Email verificado: {}", email);
        return buildResponse(token, usuario);
    }

    // ─── Reenviar código de verificación de email ─────────────────────────────

    @Transactional
    public void reenviarVerificacionEmail(String email) {
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("No existe esa cuenta"));
        if (usuario.getEmailVerificado()) {
            throw new BadRequestException("El email ya está verificado");
        }
        enviarCodigoVerificacionEmail(email);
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
        } catch (Exception e) {
            throw new BadRequestException("Token de Google inválido");
        }
        if (googleToken == null) throw new BadRequestException("Token de Google inválido o expirado");

        GoogleIdToken.Payload payload = googleToken.getPayload();
        String email      = payload.getEmail();
        String nombre     = (String) payload.get("name");
        String fotoPerfil = (String) payload.get("picture");

        log.info("Google login: {}", email);

        // Verificar si ya existe
        boolean esNuevo = !usuarioRepository.existsByEmail(email);

        Usuario usuario = usuarioRepository.findByEmail(email)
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
                    return usuarioRepository.save(nuevo);
                });

        // Actualizar foto si cambió
        if (fotoPerfil != null && !fotoPerfil.equals(usuario.getFotoPerfil())) {
            usuario.setFotoPerfil(fotoPerfil);
            usuarioRepository.save(usuario);
        }

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());

        AuthResponse response = buildResponse(token, usuario);
        // Indicar al frontend si debe completar el perfil
        response.setPerfilIncompleto(usuario.getRol() == null);
        response.setEsNuevo(esNuevo);

        log.info("Google login exitoso: {} (nuevo={})", email, esNuevo);
        return response;
    }

    // ─── Completar perfil Google (elegir rol + campos) ────────────────────────

    @Transactional
    public AuthResponse completarPerfilGoogle(Long usuarioId, CompletarPerfilRequest request) {
        // Solo el propio usuario (con el token recibido al entrar con Google) completa su perfil
        controlAcceso.verificarMismoUsuario(usuarioId);
        verificarRolRegistrable(request.getRol());

        Usuario usuario = usuarioRepository.findById(usuarioId)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));

        if (usuario.getRol() != null) {
            throw new BadRequestException("El perfil ya fue completado");
        }

        usuario.setRol(request.getRol());
        usuario.setCarrera(request.getCarrera());
        usuario.setCiclo(request.getCiclo());
        usuario.setRuc(request.getRuc());
        usuario.setSector(request.getSector());
        usuarioRepository.save(usuario);

        if (request.getRol() == Rol.EMPRESA) {
            Empresa empresa = Empresa.builder()
                    .nombre(usuario.getNombre())
                    .ruc(request.getRuc())
                    .sector(request.getSector())
                    .activa(true)
                    .build();
            empresa.setInstitucionId(usuario.getInstitucionId());
            usuario.setEmpresa(empresaRepository.save(empresa));
            usuarioRepository.save(usuario);
        }

        enviarBienvenidaAsync(usuario.getEmail(), usuario.getNombre(),
                              usuario.getRol().name());

        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        return buildResponse(token, usuario);
    }

    // ─── Activar cuenta invitada ──────────────────────────────────────────────

    @Transactional
    public AuthResponse activarInvitacion(ActivarInvitacionRequest req) {
        String email = req.getEmail().trim().toLowerCase();
        CodigoVerificacion cv = codigoRepo
                .findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(email, InvitacionService.TIPO_INVITACION)
                .orElseThrow(() -> new BadRequestException("No hay una invitación pendiente para este correo"));
        if (LocalDateTime.now().isAfter(cv.getExpiraEn())) {
            throw new BadRequestException("La invitación expiró. Pide que te inviten de nuevo.");
        }
        if (!cv.getCodigo().equals(req.getCodigo().trim())) {
            throw new BadRequestException("Código incorrecto");
        }

        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        if (!InvitacionService.esPendiente(usuario)) {
            throw new BadRequestException("Esta cuenta ya fue activada");
        }

        cv.setUsado(true);
        codigoRepo.save(cv);
        usuario.setPassword(passwordEncoder.encode(req.getPassword()));
        usuario.setActivo(true);
        usuario.setEmailVerificado(true);
        usuarioRepository.save(usuario);

        enviarBienvenidaAsync(usuario.getEmail(), usuario.getNombre(), usuario.getRol().name());
        log.info("Cuenta invitada activada: {}", email);
        String token = jwtUtils.generateToken(usuario.getEmail(), usuario.getInstitucionId());
        return buildResponse(token, usuario);
    }

    // ─── Me ──────────────────────────────────────────────────────────────────

    public AuthResponse.UserInfo getMe(String email) {
        Usuario u = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        return toUserInfo(u);
    }

    // ─── Recuperar contraseña ─────────────────────────────────────────────────

    @Transactional
    public void solicitarRecuperacion(String email) {
        usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException(
                        "No existe una cuenta con ese correo"));

        codigoRepo.invalidarCodigos(email, TIPO_RECUPERAR);
        String codigo = generarCodigo();
        codigoRepo.save(CodigoVerificacion.builder()
                .email(email).codigo(codigo).tipo(TIPO_RECUPERAR)
                .usado(false).expiraEn(LocalDateTime.now().plusMinutes(10)).build());

        enviarCodigoRecuperacionAsync(email, codigo);
        log.info("Código recuperación enviado a: {}", email);
    }

    @Transactional
    public void confirmarRecuperacion(ConfirmarRecuperacionRequest req) {
        if (!req.getNuevaPassword().equals(req.getConfirmarPassword())) {
            throw new BadRequestException("Las contraseñas no coinciden");
        }
        CodigoVerificacion cv = codigoRepo
                .findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(req.getEmail(), TIPO_RECUPERAR)
                .orElseThrow(() -> new BadRequestException("No hay código activo."));

        if (LocalDateTime.now().isAfter(cv.getExpiraEn()))
            throw new BadRequestException("El código ha expirado.");
        if (!cv.getCodigo().equals(req.getCodigo()))
            throw new BadRequestException("Código incorrecto");

        cv.setUsado(true);
        codigoRepo.save(cv);

        Usuario u = usuarioRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        u.setPassword(passwordEncoder.encode(req.getNuevaPassword()));
        usuarioRepository.save(u);

        enviarPasswordCambiadoAsync(u.getEmail(), u.getNombre());
    }

    // ─── Helpers privados ─────────────────────────────────────────────────────

    private void enviarCodigoVerificacionEmail(String email) {
        codigoRepo.invalidarCodigos(email, TIPO_VERIFICAR_EMAIL);
        String codigo = generarCodigo();
        codigoRepo.save(CodigoVerificacion.builder()
                .email(email).codigo(codigo).tipo(TIPO_VERIFICAR_EMAIL)
                .usado(false).expiraEn(LocalDateTime.now().plusMinutes(15)).build());
        enviarVerificacionEmailAsync(email, codigo);
    }

    private void enviarCodigo2FA(String email) {
        codigoRepo.invalidarCodigos(email, TIPO_2FA);
        String codigo = generarCodigo();
        codigoRepo.save(CodigoVerificacion.builder()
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

    private String generarCodigo() {
        return String.format("%06d", new SecureRandom().nextInt(1_000_000));
    }

    // ─── Async ────────────────────────────────────────────────────────────────

    @Async
    protected void enviarBienvenidaAsync(String email, String nombre, String rol) {
        try { emailService.enviarBienvenida(email, nombre, rol); }
        catch (Exception e) { log.warn("No se pudo enviar bienvenida: {}", e.getMessage()); }
    }

    @Async
    protected void enviarVerificacionEmailAsync(String email, String codigo) {
        try { emailService.enviarCodigoVerificacion(email, codigo); }
        catch (Exception e) { log.warn("No se pudo enviar verificación: {}", e.getMessage()); }
    }

    @Async
    protected void enviar2FAAsync(String email, String codigo) {
        try { emailService.enviarCodigo2FA(email, codigo); }
        catch (Exception e) { log.warn("No se pudo enviar 2FA: {}", e.getMessage()); }
    }

    @Async
    protected void enviarCodigoRecuperacionAsync(String email, String codigo) {
        try { emailService.enviarCodigoRecuperacion(email, codigo); }
        catch (Exception e) { log.warn("No se pudo enviar recuperación: {}", e.getMessage()); }
    }

    @Async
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