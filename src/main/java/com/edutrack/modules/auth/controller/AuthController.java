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
    public ResponseEntity<ApiResponse<Void>> register(
            @Valid @RequestBody RegisterRequest request) {
        authService.register(request);
        return ResponseEntity.ok(
                ApiResponse.ok("Revisa tu correo para verificar tu cuenta", null));
    }

    @GetMapping("/me")
    public ResponseEntity<ApiResponse<AuthResponse.UserInfo>> me(
            @AuthenticationPrincipal UserDetails userDetails) {
        if (userDetails == null)
            return ResponseEntity.status(401).body(ApiResponse.error("No autorizado"));
        return ResponseEntity.ok(
                ApiResponse.ok(authService.getMe(userDetails.getUsername())));
    }

    // ── Verificación de email ─────────────────────────────────────────────────

    @PostMapping("/verificar-email")
    public ResponseEntity<ApiResponse<AuthResponse>> verificarEmail(
            @Valid @RequestBody VerificarEmailRequest req) {
        return ResponseEntity.ok(
                ApiResponse.ok("Email verificado correctamente",
                        authService.verificarEmail(req.getEmail(), req.getCodigo())));
    }

    @PostMapping("/reenviar-verificacion")
    public ResponseEntity<ApiResponse<Void>> reenviarVerificacion(
            @RequestBody Map<String, String> body) {
        authService.reenviarVerificacionEmail(body.get("email"));
        return ResponseEntity.ok(ApiResponse.ok("Si la cuenta existe y no está verificada, te enviamos un código nuevo", null));
    }

    // ── 2FA ──────────────────────────────────────────────────────────────────

    @PostMapping("/verificar-2fa")
    public ResponseEntity<ApiResponse<AuthResponse>> verificar2FA(
            @Valid @RequestBody Verificar2FARequest req) {
        return ResponseEntity.ok(
                ApiResponse.ok("Acceso concedido",
                        authService.verificar2FA(req.getEmail(), req.getCodigo())));
    }

    // ── Google OAuth ──────────────────────────────────────────────────────────

    @PostMapping("/google")
    public ResponseEntity<ApiResponse<AuthResponse>> googleLogin(
            @RequestBody Map<String, String> body) {
        return ResponseEntity.ok(
                ApiResponse.ok(authService.loginConGoogle(body.get("token"), body.get("codigoInstitucion"))));
    }

    @PostMapping("/completar-perfil")
    public ResponseEntity<ApiResponse<AuthResponse>> completarPerfil(
            @RequestParam Long usuarioId,
            @Valid @RequestBody CompletarPerfilRequest request) {
        return ResponseEntity.ok(
                ApiResponse.ok("Perfil completado",
                        authService.completarPerfilGoogle(usuarioId, request)));
    }

    // ── Recuperar contraseña ──────────────────────────────────────────────────

    @PostMapping("/solicitar-recuperacion")
    public ResponseEntity<ApiResponse<Void>> solicitarRecuperacion(
            @Valid @RequestBody RecuperarPasswordRequest req) {
        authService.solicitarRecuperacion(req.getEmail());
        return ResponseEntity.ok(ApiResponse.ok("Si el correo está registrado, te enviamos un código", null));
    }

    @PostMapping("/confirmar-recuperacion")
    public ResponseEntity<ApiResponse<Void>> confirmarRecuperacion(
            @Valid @RequestBody ConfirmarRecuperacionRequest req) {
        authService.confirmarRecuperacion(req);
        return ResponseEntity.ok(ApiResponse.ok("Contraseña restablecida", null));
    }

    // ── Activar cuenta invitada (supervisores, coordinadores) ──────────────────

    @PostMapping("/activar-invitacion")
    public ResponseEntity<ApiResponse<AuthResponse>> activarInvitacion(
            @Valid @RequestBody ActivarInvitacionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Cuenta activada", authService.activarInvitacion(req)));
    }
}