// src/main/java/com/edutrack/modules/auth/service/AuthService.java
package com.edutrack.modules.auth.service;

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.service.EmailService;
import com.edutrack.modules.auth.dto.*;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.CodigoVerificacionRepository;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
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

    @Value("${google.client-id}")
    private String googleClientId;

    private static final String TIPO_RECUPERAR = "RECUPERAR_PASSWORD";

    // ─── Login ───────────────────────────────────────────────────────────────

    public AuthResponse login(LoginRequest request) {
        log.info("=== LOGIN ATTEMPT: {} ===", request.getEmail());

        Usuario usuario = usuarioRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> new BadRequestException("Credenciales incorrectas"));

        boolean passwordOk = passwordEncoder.matches(request.getPassword(), usuario.getPassword());
        if (!passwordOk) throw new BadRequestException("Credenciales incorrectas");

        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    request.getEmail(), request.getPassword()));
        } catch (Exception e) {
            throw new BadRequestException("Credenciales incorrectas");
        }

        String token = jwtUtils.generateToken(usuario.getEmail());
        log.info("Login exitoso: {}", usuario.getEmail());
        return buildResponse(token, usuario);
    }

    // ─── Register ────────────────────────────────────────────────────────────

    @Transactional
    public AuthResponse register(RegisterRequest request) {
        if (usuarioRepository.existsByEmail(request.getEmail())) {
            throw new BadRequestException("El correo ya está registrado");
        }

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
                .build();
        usuarioRepository.save(usuario);

        if (request.getRol() == Rol.EMPRESA) {
            Empresa empresa = Empresa.builder()
                    .nombre(request.getNombre())
                    .ruc(request.getRuc())
                    .sector(request.getSector())
                    .usuario(usuario)
                    .activa(true)
                    .build();
            empresaRepository.save(empresa);
            log.info("Empresa creada automáticamente para: {}", usuario.getEmail());
        }

        enviarBienvenidaAsync(usuario.getEmail(), usuario.getNombre(),
                              usuario.getRol().name());

        String token = jwtUtils.generateToken(usuario.getEmail());
        return buildResponse(token, usuario);
    }

    // ─── Google OAuth ─────────────────────────────────────────────────────────

    @Transactional
    public AuthResponse loginConGoogle(String idToken) {
        // 1. Verificar el token con Google
        GoogleIdTokenVerifier verifier = new GoogleIdTokenVerifier.Builder(
                new NetHttpTransport(), new GsonFactory())
                .setAudience(List.of(googleClientId))
                .build();

        GoogleIdToken googleToken;
        try {
            googleToken = verifier.verify(idToken);
        } catch (Exception e) {
            log.error("Error verificando token de Google: {}", e.getMessage());
            throw new BadRequestException("Token de Google inválido");
        }

        if (googleToken == null) {
            throw new BadRequestException("Token de Google inválido o expirado");
        }

        // 2. Extraer datos del payload
        GoogleIdToken.Payload payload = googleToken.getPayload();
        String email    = payload.getEmail();
        String nombre   = (String) payload.get("name");
        String fotoPerfil = (String) payload.get("picture");

        log.info("Google login attempt: {}", email);

        // 3. Buscar usuario existente o crear uno nuevo
        Usuario usuario = usuarioRepository.findByEmail(email)
                .orElseGet(() -> {
                    // Usuario nuevo → rol ESTUDIANTE por defecto
                    Usuario nuevo = Usuario.builder()
                            .nombre(nombre != null ? nombre : email)
                            .email(email)
                            // Contraseña aleatoria (no podrá usarla directamente)
                            .password(passwordEncoder.encode(UUID.randomUUID().toString()))
                            .rol(Rol.ESTUDIANTE)
                            .fotoPerfil(fotoPerfil)
                            .activo(true)
                            .build();
                    usuarioRepository.save(nuevo);
                    log.info("Nuevo usuario creado via Google: {}", email);
                    enviarBienvenidaAsync(nuevo.getEmail(), nuevo.getNombre(),
                                         nuevo.getRol().name());
                    return nuevo;
                });

        // 4. Actualizar foto si cambió
        if (fotoPerfil != null && !fotoPerfil.equals(usuario.getFotoPerfil())) {
            usuario.setFotoPerfil(fotoPerfil);
            usuarioRepository.save(usuario);
        }

        // 5. Generar JWT normal y responder
        String token = jwtUtils.generateToken(usuario.getEmail());
        log.info("Google login exitoso: {}", email);
        return buildResponse(token, usuario);
    }

    // ─── Me ──────────────────────────────────────────────────────────────────

    public AuthResponse.UserInfo getMe(String email) {
        Usuario u = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        return toUserInfo(u);
    }

    // ─── Recuperar contraseña — Paso 1 ───────────────────────────────────────

    @Transactional
    public void solicitarRecuperacion(String email) {
        usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException(
                        "No existe una cuenta con ese correo"));

        codigoRepo.invalidarCodigos(email, TIPO_RECUPERAR);

        String codigo = String.format("%06d",
                new SecureRandom().nextInt(1_000_000));

        codigoRepo.save(CodigoVerificacion.builder()
                .email(email)
                .codigo(codigo)
                .tipo(TIPO_RECUPERAR)
                .usado(false)
                .expiraEn(LocalDateTime.now().plusMinutes(10))
                .build());

        enviarCodigoRecuperacionAsync(email, codigo);
        log.info("Código de recuperación enviado a: {}", email);
    }

    // ─── Recuperar contraseña — Paso 2 ───────────────────────────────────────

    @Transactional
    public void confirmarRecuperacion(ConfirmarRecuperacionRequest req) {
        if (!req.getNuevaPassword().equals(req.getConfirmarPassword())) {
            throw new BadRequestException("Las contraseñas no coinciden");
        }

        CodigoVerificacion cv = codigoRepo
                .findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(
                        req.getEmail(), TIPO_RECUPERAR)
                .orElseThrow(() -> new BadRequestException(
                        "No hay un código activo. Solicita uno nuevo."));

        if (LocalDateTime.now().isAfter(cv.getExpiraEn())) {
            throw new BadRequestException("El código ha expirado. Solicita uno nuevo.");
        }

        if (!cv.getCodigo().equals(req.getCodigo())) {
            throw new BadRequestException("Código incorrecto");
        }

        cv.setUsado(true);
        codigoRepo.save(cv);

        Usuario u = usuarioRepository.findByEmail(req.getEmail())
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        u.setPassword(passwordEncoder.encode(req.getNuevaPassword()));
        usuarioRepository.save(u);

        enviarPasswordCambiadoAsync(u.getEmail(), u.getNombre());
        log.info("Password recuperado exitosamente para: {}", req.getEmail());
    }

    // ─── Async helpers ────────────────────────────────────────────────────────

    @Async
    protected void enviarBienvenidaAsync(String email, String nombre, String rol) {
        try { emailService.enviarBienvenida(email, nombre, rol); }
        catch (Exception e) { log.warn("No se pudo enviar bienvenida a {}: {}", email, e.getMessage()); }
    }

    @Async
    protected void enviarCodigoRecuperacionAsync(String email, String codigo) {
        try { emailService.enviarCodigoRecuperacion(email, codigo); }
        catch (Exception e) { log.warn("No se pudo enviar código a {}: {}", email, e.getMessage()); }
    }

    @Async
    protected void enviarPasswordCambiadoAsync(String email, String nombre) {
        try { emailService.enviarPasswordCambiado(email, nombre); }
        catch (Exception e) { log.warn("No se pudo enviar confirmación a {}: {}", email, e.getMessage()); }
    }

    // ─── Mappers ──────────────────────────────────────────────────────────────

    private AuthResponse buildResponse(String token, Usuario u) {
        return AuthResponse.builder().token(token).user(toUserInfo(u)).build();
    }

    private AuthResponse.UserInfo toUserInfo(Usuario u) {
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
                .build();
    }
}