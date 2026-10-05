package com.edutrack.modules.horas.controller;
// Endpoints para registrar y consultar horas acumuladas
import com.edutrack.common.response.ApiResponse;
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

    @PreAuthorize("hasAuthority('HORAS_REGISTRAR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Long id) {
        horasService.eliminar(id);
        return ResponseEntity.ok(ApiResponse.ok("Registro eliminado", null));
    }
}