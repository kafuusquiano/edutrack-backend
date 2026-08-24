package com.edutrack.modules.auth.service;

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.modules.auth.dto.AuthResponse;
import com.edutrack.modules.auth.dto.LoginRequest;
import com.edutrack.modules.auth.dto.RegisterRequest;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.security.jwt.JwtUtils;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class AuthService {

    private final UsuarioRepository     usuarioRepository;
    private final PasswordEncoder       passwordEncoder;
    private final JwtUtils              jwtUtils;
    private final AuthenticationManager authenticationManager;

    public AuthResponse login(LoginRequest request) {
        log.info("=== LOGIN ATTEMPT: {} ===", request.getEmail());

        // Paso 1: buscar usuario
        Usuario usuario = usuarioRepository.findByEmail(request.getEmail())
                .orElseThrow(() -> {
                    log.warn("Usuario no encontrado: {}", request.getEmail());
                    return new BadRequestException("Credenciales incorrectas");
                });

        log.info("Usuario encontrado: {}, activo: {}", usuario.getEmail(), usuario.getActivo());

        // Paso 2: verificar password con BCrypt
        boolean passwordOk = passwordEncoder.matches(request.getPassword(), usuario.getPassword());
        log.info("Password coincide: {}", passwordOk);

        if (!passwordOk) {
            log.warn("Password incorrecto para: {}", request.getEmail());
            throw new BadRequestException("Credenciales incorrectas");
        }

        // Paso 3: autenticar con Spring Security
        try {
            authenticationManager.authenticate(
                new UsernamePasswordAuthenticationToken(
                    request.getEmail(),
                    request.getPassword()
                )
            );
            log.info("AuthenticationManager: OK");
        } catch (Exception e) {
            log.error("Error AuthenticationManager: {} - {}", e.getClass().getSimpleName(), e.getMessage());
            throw new BadRequestException("Credenciales incorrectas");
        }

        // Paso 4: generar token
        String token = jwtUtils.generateToken(usuario.getEmail());
        log.info("Login exitoso, token generado para: {}", usuario.getEmail());

        return buildResponse(token, usuario);
    }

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
        String token = jwtUtils.generateToken(usuario.getEmail());
        return buildResponse(token, usuario);
    }

    public AuthResponse.UserInfo getMe(String email) {
        Usuario u = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));
        return toUserInfo(u);
    }

    private AuthResponse buildResponse(String token, Usuario u) {
        return AuthResponse.builder()
                .token(token)
                .user(toUserInfo(u))
                .build();
    }

    private AuthResponse.UserInfo toUserInfo(Usuario u) {
        return AuthResponse.UserInfo.builder()
                .id(u.getId()).nombre(u.getNombre()).email(u.getEmail())
                .rol(u.getRol()).carrera(u.getCarrera()).ciclo(u.getCiclo())
                .ruc(u.getRuc()).sector(u.getSector())
                .build();
    }
}