package com.edutrack.modules.admin.controller;
// Endpoints del administrador de la institución
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.admin.dto.AdminUsuarioDTO;
import com.edutrack.modules.admin.dto.InvitarUsuarioDTO;
import com.edutrack.modules.admin.service.AdminService;
import com.edutrack.modules.institucion.dto.InstitucionDTO;
import com.edutrack.modules.institucion.dto.InstitucionRequestDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
@RequiredArgsConstructor
public class AdminController {

    private final AdminService adminService;

    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    @GetMapping("/usuarios")
    public ResponseEntity<ApiResponse<List<AdminUsuarioDTO>>> listarUsuarios() {
        return ResponseEntity.ok(ApiResponse.ok(adminService.listarUsuarios()));
    }

    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    @PostMapping("/usuarios/invitar")
    public ResponseEntity<ApiResponse<AdminUsuarioDTO>> invitar(@Valid @RequestBody InvitarUsuarioDTO dto) {
        return ResponseEntity.ok(ApiResponse.ok("Invitación enviada", adminService.invitar(dto)));
    }

    @PreAuthorize("hasAuthority('USUARIO_GESTIONAR')")
    @PatchMapping("/usuarios/{id}/activo")
    public ResponseEntity<ApiResponse<AdminUsuarioDTO>> toggleActivo(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Estado actualizado", adminService.toggleActivo(id)));
    }

    @PreAuthorize("hasAuthority('INSTITUCION_CONFIGURAR')")
    @GetMapping("/institucion")
    public ResponseEntity<ApiResponse<InstitucionDTO>> getInstitucion() {
        return ResponseEntity.ok(ApiResponse.ok(adminService.getInstitucion()));
    }

    @PreAuthorize("hasAuthority('INSTITUCION_CONFIGURAR')")
    @PutMapping("/institucion")
    public ResponseEntity<ApiResponse<InstitucionDTO>> actualizarInstitucion(
            @Valid @RequestBody InstitucionRequestDTO dto) {
        return ResponseEntity.ok(ApiResponse.ok("Institución actualizada", adminService.actualizarInstitucion(dto)));
    }
}
