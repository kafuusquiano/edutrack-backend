package com.edutrack.modules.empresa.controller;
// Endpoints CRUD de empresas

import com.edutrack.common.exception.ResourceNotFoundException;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.service.EmpresaService;
import com.edutrack.modules.usuario.entity.Usuario;

import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;


import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;

@RestController
@RequestMapping("/api/empresas")
@RequiredArgsConstructor
public class EmpresaController {

    private final EmpresaService    empresaService;
    private final UsuarioRepository usuarioRepository;

    @GetMapping
    public ResponseEntity<ApiResponse<List<Empresa>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(empresaService.getAll()));
    }

    // ── Rutas específicas PRIMERO ──
    @PreAuthorize("hasAuthority('EMPRESA_PROPIA')")
    @GetMapping("/mi-empresa")
    public ResponseEntity<ApiResponse<Empresa>> getMiEmpresa(
            @AuthenticationPrincipal UserDetails userDetails) {
        Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        return ResponseEntity.ok(ApiResponse.ok(empresaService.getByUsuarioId(usuario.getId())));
    }

    @PreAuthorize("hasAuthority('EMPRESA_PROPIA')")
    @PutMapping("/mi-empresa")
    public ResponseEntity<ApiResponse<Empresa>> updateMiEmpresa(
            @AuthenticationPrincipal UserDetails userDetails,
            @RequestBody Empresa datos) {
        Usuario usuario = usuarioRepository.findByEmail(userDetails.getUsername())
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        Empresa empresa = empresaService.getByUsuarioId(usuario.getId());
        return ResponseEntity.ok(ApiResponse.ok(
                "Empresa actualizada", empresaService.update(empresa.getId(), datos)));
    }

    // ── Rutas con variable DESPUÉS ──
    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Empresa>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(empresaService.getById(id)));
    }

    @PreAuthorize("hasAuthority('EMPRESA_GESTIONAR')")
    @PostMapping
    public ResponseEntity<ApiResponse<Empresa>> create(@RequestBody Empresa empresa) {
        return ResponseEntity.ok(ApiResponse.ok("Empresa registrada", empresaService.create(empresa)));
    }

    @PreAuthorize("hasAuthority('EMPRESA_GESTIONAR')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Empresa>> update(
            @PathVariable Long id, @RequestBody Empresa datos) {
        return ResponseEntity.ok(ApiResponse.ok("Empresa actualizada", empresaService.update(id, datos)));
    }

    @PreAuthorize("hasAuthority('EMPRESA_GESTIONAR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        empresaService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Empresa eliminada", null));
    }
}