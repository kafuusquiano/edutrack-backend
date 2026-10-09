package com.edutrack.modules.evaluacion.controller;
// Endpoints para registrar evaluaciones bidireccionales
import com.edutrack.shared.response.ApiResponse;
import com.edutrack.modules.evaluacion.dto.EvaluacionResponseDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.evaluacion.dto.EvaluacionDTO;
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.service.EvaluacionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/evaluaciones")
@RequiredArgsConstructor
public class EvaluacionController {

    private final EvaluacionService evaluacionService;

    @GetMapping("/solicitud/{solicitudId}")
    public ResponseEntity<ApiResponse<List<EvaluacionResponseDTO>>> getBySolicitud(
            @PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok(
                evaluacionService.getBySolicitud(solicitudId)));
    }

    @PreAuthorize("hasAuthority('EVALUACION_CREAR')")
    @PostMapping
    public ResponseEntity<ApiResponse<EvaluacionResponseDTO>> create(
            @Valid @RequestBody EvaluacionDTO dto) {
        return ResponseEntity.ok(ApiResponse.ok(
                "Evaluación registrada correctamente",
                evaluacionService.create(dto)));
    }
}