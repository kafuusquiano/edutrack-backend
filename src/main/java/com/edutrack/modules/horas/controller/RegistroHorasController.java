package com.edutrack.modules.horas.controller;
// Endpoints para registrar y consultar horas acumuladas
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.horas.dto.RegistroHorasDTO;
import com.edutrack.modules.horas.entity.RegistroHoras;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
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

    private final RegistroHorasRepository horasRepository;
    private final SolicitudRepository solicitudRepository;

    @GetMapping("/solicitud/{id}")
    public ResponseEntity<ApiResponse<List<RegistroHoras>>> getBySolicitud(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(horasRepository.findBySolicitudId(id)));
    }

    @GetMapping("/total/{id}")
    public ResponseEntity<ApiResponse<Map<String, Integer>>> getTotal(@PathVariable Long id) {
        Integer total = horasRepository.sumHorasBySolicitudId(id);
        return ResponseEntity.ok(ApiResponse.ok(Map.of("total", total)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<RegistroHoras>> registrar(@Valid @RequestBody RegistroHorasDTO dto) {
        var solicitud = solicitudRepository.findById(dto.getSolicitudId())
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));
        RegistroHoras rh = RegistroHoras.builder()
                .solicitud(solicitud)
                .fecha(dto.getFecha())
                .horas(dto.getHoras())
                .descripcion(dto.getDescripcion())
                .build();
        return ResponseEntity.ok(ApiResponse.ok("Horas registradas", horasRepository.save(rh)));
    }
}