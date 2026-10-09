package com.edutrack.modules.reporte.controller;
// Endpoints de KPIs: convenios activos, estudiantes en riesgo

import com.edutrack.shared.response.ApiResponse;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.reporte.dto.ReporteDTO;
import com.edutrack.modules.reporte.service.ReporteService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@RestController
@PreAuthorize("hasAuthority('REPORTE_VER')")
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

    @GetMapping("/por-carrera")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> porCarrera() {
        return ResponseEntity.ok(ApiResponse.ok(reporteService.porCarrera()));
    }

    @GetMapping("/por-empresa")
    public ResponseEntity<ApiResponse<List<Map<String, Object>>>> porEmpresa() {
        return ResponseEntity.ok(ApiResponse.ok(reporteService.porEmpresa()));
    }

    @GetMapping("/exportar")
    public ResponseEntity<byte[]> exportarExcel() throws IOException {
        byte[] excel = reporteService.exportarExcel();
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION,
                        "attachment; filename=reporte-edutrack.xlsx")
                .contentType(MediaType.parseMediaType(
                        "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                .body(excel);
    }
}