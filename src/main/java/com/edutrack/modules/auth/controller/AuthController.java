// src/main/java/com/edutrack/modules/auth/controller/AuthController.java
package com.edutrack.modules.auth.controller;

import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.auth.dto.*;
import com.edutrack.modules.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(
            @Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(authService.login(request)));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(
            @Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(
                ApiResponse.ok("Registro exitoso", authService.register(request)));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AuthResponse.UserInfo>> me(
            @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null)
            return ResponseEntity.status(401).body(ApiResponse.error("No autorizado"));
        return ResponseEntity.ok(
                ApiResponse.ok(authService.getMe(userDetails.getUsername())));
    }

    @PostMapping("/solicitar-recuperacion")
    public ResponseEntity<ApiResponse<Void>> solicitarRecuperacion(
            @Valid @RequestBody RecuperarPasswordRequest req) {
        authService.solicitarRecuperacion(req.getEmail());
        return ResponseEntity.ok(
                ApiResponse.ok("Código enviado a tu correo electrónico", null));
    }

    @PostMapping("/confirmar-recuperacion")
    public ResponseEntity<ApiResponse<Void>> confirmarRecuperacion(
            @Valid @RequestBody ConfirmarRecuperacionRequest req) {
        authService.confirmarRecuperacion(req);
        return ResponseEntity.ok(
                ApiResponse.ok("Contraseña restablecida correctamente", null));
    }

    // ── Google OAuth ──────────────────────────────────────────────────────────

    @PostMapping("/google")
    public ResponseEntity<ApiResponse<AuthResponse>> googleLogin(
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(
                ApiResponse.ok(authService.loginConGoogle(body.get("token"))));
    }
}