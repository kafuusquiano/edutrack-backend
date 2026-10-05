package com.edutrack.modules.empresa.controller;
// Endpoints CRUD de empresas

import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.empresa.dto.EmpresaDTO;
import com.edutrack.modules.empresa.dto.EmpresaRequestDTO;
import com.edutrack.modules.empresa.service.EmpresaService;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/empresas")
@RequiredArgsConstructor
public class EmpresaController {

    private final EmpresaService    empresaService;
    private final UsuarioRepository usuarioRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<List<EmpresaDTO>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(empresaService.getAll()));
    }

    // ── Rutas específicas PRIMERO ──
    @PreAuthorize("hasAuthority('EMPRESA_PROPIA')")
    @GetMapping("/mi-empresa")
    public ResponseEntity<ApiResponse<EmpresaDTO>> getMiEmpresa(
            @AuthenticationPrincipal UserDetails userDetails) {
        return ResponseEntity.ok(ApiResponse.ok(empresaService.getMiEmpresa(usuarioId(userDetails))));
    }

    @PreAuthorize("hasAuthority('EMPRESA_PROPIA')")
    @PutMapping("/mi-empresa")
    public ResponseEntity<ApiResponse<EmpresaDTO>> updateMiEmpresa(
            @AuthenticationPrincipal UserDetails userDetails,
            @Valid @RequestBody EmpresaRequestDTO datos) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Empresa actualizada", empresaService.updateMiEmpresa(usuarioId(userDetails), datos)));
    }

    // ── Rutas con variable DESPUÉS ──
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<EmpresaDTO>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(empresaService.getById(id)));
    }

    @PreAuthorize("hasAuthority('EMPRESA_GESTIONAR')")
    @PostMapping
    public ResponseEntity<ApiResponse<EmpresaDTO>> create(@Valid @RequestBody EmpresaRequestDTO datos) {
        return ResponseEntity.ok(ApiResponse.ok("Empresa registrada", empresaService.create(datos)));
    }

    @PreAuthorize("hasAuthority('EMPRESA_GESTIONAR')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<EmpresaDTO>> update(
            @PathVariable Long id, @Valid @RequestBody EmpresaRequestDTO datos) {
        return ResponseEntity.ok(ApiResponse.ok("Empresa actualizada", empresaService.update(id, datos)));
    }

    @PreAuthorize("hasAuthority('EMPRESA_GESTIONAR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        empresaService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Empresa eliminada", null));
    }

    private Long usuarioId(UserDetails userDetails) {
        Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        return usuario.getId();
    }
}
