package com.edutrack.modules.usuario.controller;
// Endpoints CRUD de usuarios
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<Usuario>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(usuarioService.getAll()));
    }

    @GetMapping("/rol/{rol}")
    public ResponseEntity<ApiResponse<List<Usuario>>> getByRol(@PathVariable Rol rol) {
        return ResponseEntity.ok(ApiResponse.ok(usuarioService.getByRol(rol)));
    }

    @GetMapping("/perfil")
    public ResponseEntity<ApiResponse<Usuario>> getPerfil(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.ok(
                usuarioService.getByEmail(userDetails.getUsername())));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Usuario>> update(
            @PathVariable Long id,
            @RequestBody Usuario datos) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Perfil actualizado", usuarioService.update(id, datos)));
    }
}