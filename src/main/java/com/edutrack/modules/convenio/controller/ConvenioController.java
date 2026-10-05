package com.edutrack.modules.convenio.controller;
// Endpoints CRUD de convenios universidad-empresa
import com.edutrack.common.response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.service.ConvenioService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/convenios")
@RequiredArgsConstructor
public class ConvenioController {

    private final ConvenioService convenioService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<Convenio>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(convenioService.getAll()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<Convenio>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(convenioService.getById(id)));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<ApiResponse<List<Convenio>>> getByEmpresa(
            @PathVariable Long empresaId) {
        return ResponseEntity.ok(ApiResponse.ok(convenioService.getByEmpresa(empresaId)));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @GetMapping("/por-vencer")
    public ResponseEntity<ApiResponse<List<Convenio>>> getPorVencer() {
        return ResponseEntity.ok(ApiResponse.ok(convenioService.getPorVencer()));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @PostMapping
    public ResponseEntity<ApiResponse<Convenio>> create(@RequestBody Convenio convenio) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Convenio creado", convenioService.create(convenio)));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<Convenio>> update(
            @PathVariable Long id,
            @RequestBody Convenio datos) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Convenio actualizado", convenioService.update(id, datos)));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        convenioService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Convenio eliminado", null));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ApiResponse<Convenio>> toggle(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Estado actualizado", convenioService.toggleActivo(id)));
    }
}