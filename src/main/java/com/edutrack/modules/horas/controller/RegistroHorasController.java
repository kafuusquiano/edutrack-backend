package com.edutrack.modules.horas.controller;
// Endpoints para registrar y consultar horas acumuladas
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.horas.entity.EstadoHoras;
import com.edutrack.modules.horas.dto.RevisionHorasDTO;
import com.edutrack.modules.horas.dto.RegistroHorasResponseDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.horas.dto.RegistroHorasDTO;
import com.edutrack.modules.horas.entity.RegistroHoras;
import com.edutrack.modules.horas.service.RegistroHorasService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/horas")
@RequiredArgsConstructor
public class RegistroHorasController {

    private final RegistroHorasService horasService;

    @GetMapping("/solicitud/{solicitudId}")
    public ResponseEntity<ApiResponse<List<RegistroHorasResponseDTO>>> getBySolicitud(
            @PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok(horasService.getBySolicitud(solicitudId)));
    }

    @GetMapping("/total/{solicitudId}")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> getTotal(
            @PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok(horasService.getTotalHoras(solicitudId)));
    }

    @PreAuthorize("hasAuthority('HORAS_REGISTRAR')")
    @PostMapping
    public ResponseEntity<ApiResponse<RegistroHorasResponseDTO>> registrar(
            @Valid @RequestBody RegistroHorasDTO dto) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Horas registradas", horasService.registrar(dto)));
    }

    // Corregir un registro pendiente o rechazado (vuelve a revisión)
    @PreAuthorize("hasAuthority('HORAS_REGISTRAR')")
    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<RegistroHorasResponseDTO>> editar(
            @PathVariable Long id, @Valid @RequestBody RegistroHorasDTO dto) {
        return ResponseEntity.ok(ApiResponse.ok("Registro actualizado", horasService.editar(id, dto)));
    }

    // Bandeja de quien revisa: horas pendientes de sus prácticas
    @PreAuthorize("hasAuthority('HORAS_REVISAR')")
    @GetMapping("/pendientes")
    public ResponseEntity<ApiResponse<List<RegistroHorasResponseDTO>>> pendientes() {
        return ResponseEntity.ok(ApiResponse.ok(horasService.pendientesDeRevision()));
    }

    // Aprobar o rechazar uno o varios registros a la vez
    @PreAuthorize("hasAuthority('HORAS_REVISAR')")
    @PostMapping("/revision")
    public ResponseEntity<ApiResponse<List<RegistroHorasResponseDTO>>> revisar(@Valid @RequestBody RevisionHorasDTO dto) {
        String mensaje = dto.getEstado() == EstadoHoras.APROBADO ? "Horas aprobadas" : "Horas rechazadas";
        return ResponseEntity.ok(ApiResponse.ok(mensaje, horasService.revisar(dto)));
    }

    @PreAuthorize("hasAuthority('HORAS_REGISTRAR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Long id) {
        horasService.eliminar(id);
        return ResponseEntity.ok(ApiResponse.ok("Registro eliminado", null));
    }
}