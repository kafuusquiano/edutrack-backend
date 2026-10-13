package com.edutrack.modules.convenio.controller;
// Endpoints CRUD de convenios universidad-empresa
import com.edutrack.shared.response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.convenio.dto.ConvenioDTO;
import com.edutrack.modules.convenio.dto.ConvenioRequestDTO;
import com.edutrack.modules.convenio.dto.RenovarConvenioRequest;
import jakarta.validation.Valid;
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
    public ResponseEntity<ApiResponse<List<ConvenioDTO>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(convenioService.getAll()));
    }

    @GetMapping("/{id}")
    public ResponseEntity<ApiResponse<ConvenioDTO>> getById(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(convenioService.getById(id)));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @GetMapping("/empresa/{empresaId}")
    public ResponseEntity<ApiResponse<List<ConvenioDTO>>> getByEmpresa(
            @PathVariable Long empresaId) {
        return ResponseEntity.ok(ApiResponse.ok(convenioService.getByEmpresa(empresaId)));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @GetMapping("/por-vencer")
    public ResponseEntity<ApiResponse<List<ConvenioDTO>>> getPorVencer() {
        return ResponseEntity.ok(ApiResponse.ok(convenioService.getPorVencer()));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @PostMapping
    public ResponseEntity<ApiResponse<ConvenioDTO>> create(@Valid @RequestBody ConvenioRequestDTO dto) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Convenio creado", convenioService.create(dto)));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<ConvenioDTO>> update(
            @PathVariable Long id,
            @Valid @RequestBody ConvenioRequestDTO dto) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Convenio actualizado", convenioService.update(id, dto)));
    }

    // Alarga la fecha de fin y recalcula el estado (vigente / por vencer)
    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @PatchMapping("/{id}/renovar")
    public ResponseEntity<ApiResponse<ConvenioDTO>> renovar(
            @PathVariable Long id,
            @Valid @RequestBody RenovarConvenioRequest dto) {
        return ResponseEntity.ok(ApiResponse.ok("Convenio renovado", convenioService.renovar(id, dto.fechaFin())));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> delete(@PathVariable Long id) {
        convenioService.delete(id);
        return ResponseEntity.ok(ApiResponse.ok("Convenio eliminado", null));
    }

    @PreAuthorize("hasAuthority('CONVENIO_GESTIONAR')")
    @PatchMapping("/{id}/toggle")
    public ResponseEntity<ApiResponse<ConvenioDTO>> toggle(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Estado actualizado", convenioService.toggleActivo(id)));
    }
}