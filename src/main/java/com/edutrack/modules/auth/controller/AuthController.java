package com.edutrack.modules.auth.controller;
// Endpoints: /login, /register, /refresh-token
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.auth.dto.AuthResponse;
import com.edutrack.modules.auth.dto.LoginRequest;
import com.edutrack.modules.auth.dto.RegisterRequest;
import com.edutrack.modules.auth.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/login")
    public ResponseEntity<ApiResponse<AuthResponse>> login(@Valid @RequestBody LoginRequest request) {
        return ResponseEntity.ok(ApiResponse.ok(authService.login(request)));
    }

    @PostMapping("/register")
    public ResponseEntity<ApiResponse<AuthResponse>> register(@Valid @RequestBody RegisterRequest request) {
        return ResponseEntity.ok(ApiResponse.ok("Registro exitoso", authService.register(request)));
    }

    @GetMapping("/me")
public ResponseEntity<ApiResponse<AuthResponse.UserInfo>> me(
        @AuthenticationPrincipal UserDetails userDetails) {

    if (userDetails == null) {
        return ResponseEntity.status(401)
                .body(ApiResponse.error("No autorizado"));
    }

    return ResponseEntity.ok(
            ApiResponse.ok(authService.getMe(userDetails.getUsername()))
    );
}
}