package com.edutrack.modules.reporte.controller;
// Endpoints de KPIs: convenios activos, estudiantes en riesgo
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.reporte.dto.ReporteDTO;
import com.edutrack.modules.reporte.service.ReporteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reportes")
@RequiredArgsConstructor
public class ReporteController {

    private final ReporteService reporteService;

    @GetMapping("/kpis")
    public ResponseEntity<ApiResponse<ReporteDTO>> getKPIs() {
        return ResponseEntity.ok(ApiResponse.ok(reporteService.getKPIs()));
    }

    @GetMapping("/estudiantes-riesgo")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> getEstudiantesRiesgo() {
        return ResponseEntity.ok(ApiResponse.ok(reporteService.getEstudiantesRiesgo()));
    }
}