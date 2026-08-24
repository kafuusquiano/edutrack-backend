package com.edutrack.modules.auth.service;
// Lógica de autenticación y generación de tokens

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.modules.auth.dto.AuthResponse;
import com.edutrack.modules.auth.dto.LoginRequest;
import com.edutrack.modules.auth.dto.RegisterRequest;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.security.jwt.JwtUtils;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.AuthenticationManager;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AuthService {

    private final UsuarioRepository usuarioRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtUtils jwtUtils;
    private final AuthenticationManager authenticationManager;

    public AuthResponse login(LoginRequest request) {
    try {
        authenticationManager.authenticate(
            new UsernamePasswordAuthenticationToken(
                request.getEmail(), 
                request.getPassword()
            )
        );
    } catch (Exception e) {
        throw new BadRequestException("Credenciales incorrectas: " + e.getMessage());
    }

    Usuario usuario = usuarioRepository.findByEmail(request.getEmail())
            .orElseThrow(() -> new BadRequestException("Usuario no encontrado"));

    String token = jwtUtils.generateToken(usuario.getEmail());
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
        return AuthResponse.UserInfo.builder()
                .id(u.getId()).nombre(u.getNombre()).email(u.getEmail())
                .rol(u.getRol()).carrera(u.getCarrera()).ciclo(u.getCiclo())
                .ruc(u.getRuc()).sector(u.getSector())
                .build();
    }

    private AuthResponse buildResponse(String token, Usuario u) {
        return AuthResponse.builder()
                .token(token)
                .user(AuthResponse.UserInfo.builder()
                        .id(u.getId()).nombre(u.getNombre()).email(u.getEmail())
                        .rol(u.getRol()).carrera(u.getCarrera()).ciclo(u.getCiclo())
                        .ruc(u.getRuc()).sector(u.getSector())
                        .build())
                .build();
    }
}