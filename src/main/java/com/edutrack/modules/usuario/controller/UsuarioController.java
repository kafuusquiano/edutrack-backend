package com.edutrack.modules.usuario.controller;

import com.edutrack.common.response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.auth.dto.CambiarPasswordRequest;
import com.edutrack.modules.usuario.dto.UsuarioDTO;
import com.edutrack.modules.usuario.dto.UsuarioRequestDTO;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/usuarios")
@RequiredArgsConstructor
public class UsuarioController {

    private final UsuarioService usuarioService;

    // ─── Consultas ──────────────────────────────────────────────────────────

    @PreAuthorize("hasAuthority('USUARIO_LISTAR')")
    @GetMapping
    public ResponseEntity<ApiResponse<List<UsuarioDTO>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(usuarioService.getAll()));
    }

    @PreAuthorize("hasAuthority('USUARIO_LISTAR')")
    @GetMapping("/rol/{rol}")
    public ResponseEntity<ApiResponse<List<UsuarioDTO>>> getByRol(@PathVariable Rol rol) {
        return ResponseEntity.ok(ApiResponse.ok(usuarioService.getByRol(rol)));
    }

    @GetMapping("/perfil")
    public ResponseEntity<ApiResponse<UsuarioDTO>> getPerfil(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(
                ApiResponse.ok(usuarioService.getByEmail(userDetails.getUsername())));
    }

    // ─── Actualizar datos ────────────────────────────────────────────────────

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<UsuarioDTO>> update(
            @PathVariable Long id,
            @Valid @RequestBody UsuarioRequestDTO datos) {
        return ResponseEntity.ok(
                ApiResponse.ok("Perfil actualizado", usuarioService.update(id, datos)));
    }

    // ─── Foto de perfil ──────────────────────────────────────────────────────

    @PostMapping(value = "/{id}/foto",
                 consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<UsuarioDTO>> subirFoto(
            @PathVariable Long id,
            @RequestParam("file") MultipartFile file) {
        return ResponseEntity.ok(
                ApiResponse.ok("Foto actualizada", usuarioService.actualizarFoto(id, file)));
    }

    @DeleteMapping("/{id}/foto")
    public ResponseEntity<ApiResponse<UsuarioDTO>> eliminarFoto(
            @PathVariable Long id) {
        return ResponseEntity.ok(
                ApiResponse.ok("Foto eliminada", usuarioService.eliminarFoto(id)));
    }

    // ─── Cambio de password en 2 pasos ──────────────────────────────────────

    @PostMapping("/solicitar-codigo-password")
    public ResponseEntity<ApiResponse<Void>> solicitarCodigo(
            @AuthenticationPrincipal UserDetails userDetails) {
        usuarioService.solicitarCodigoCambioPassword(userDetails.getUsername());
        return ResponseEntity.ok(
                ApiResponse.ok("Código enviado a tu correo electrónico", null));
    }

    @PostMapping("/cambiar-password")
    public ResponseEntity<ApiResponse<Map<String, String>>> cambiarPassword(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody CambiarPasswordRequest req) {
        // Las demás sesiones se cierran; esta sigue con el token nuevo
        String token = usuarioService.cambiarPassword(
                userDetails.getUsername(),
                req.getCodigo(),
                req.getNuevaPassword(),
                req.getConfirmarPassword());
        return ResponseEntity.ok(
                ApiResponse.ok("Contraseña actualizada correctamente", Map.of("token", token)));
    }

     // ─── Activar / desactivar 2FA ────────────────────────────────────────────
 
    @PostMapping("/toggle-2fa")
    public ResponseEntity<ApiResponse<UsuarioDTO>> toggle2FA(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Map<String, Boolean> body) {
        boolean activar = Boolean.TRUE.equals(body.get("activar"));
        return ResponseEntity.ok(
                ApiResponse.ok(
                        activar ? "Verificación en 2 pasos activada"
                                : "Verificación en 2 pasos desactivada",
                        usuarioService.toggle2FA(userDetails.getUsername(), activar)));
    }
 
}