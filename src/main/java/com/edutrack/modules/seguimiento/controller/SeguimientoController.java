package com.edutrack.modules.seguimiento.controller;
// Plan de prácticas y bitácora semanal (los permisos por práctica los verifica SeguimientoService)
import com.edutrack.shared.response.ApiResponse;
import com.edutrack.modules.seguimiento.dto.*;
import com.edutrack.modules.seguimiento.service.SeguimientoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/seguimiento")
@RequiredArgsConstructor
public class SeguimientoController {

    private final SeguimientoService seguimientoService;

    // ── Plan ──

    @GetMapping("/{solicitudId}/plan")
    public ResponseEntity<ApiResponse<PlanPracticaDTO>> getPlan(@PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok(seguimientoService.getPlan(solicitudId)));
    }

    @PutMapping("/{solicitudId}/plan")
    public ResponseEntity<ApiResponse<PlanPracticaDTO>> guardarPlan(@PathVariable Long solicitudId,
                                                                    @Valid @RequestBody PlanPracticaRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Plan guardado", seguimientoService.guardarPlan(solicitudId, req)));
    }

    @PostMapping("/{solicitudId}/plan/enviar")
    public ResponseEntity<ApiResponse<PlanPracticaDTO>> enviarPlan(@PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok("Plan enviado a la coordinación", seguimientoService.enviarPlan(solicitudId)));
    }

    @PostMapping("/{solicitudId}/plan/revision")
    public ResponseEntity<ApiResponse<PlanPracticaDTO>> revisarPlan(@PathVariable Long solicitudId,
                                                                    @Valid @RequestBody RevisionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok(seguimientoService.revisarPlan(solicitudId, req)));
    }

    @GetMapping("/planes/por-revisar")
    public ResponseEntity<ApiResponse<List<PlanPracticaDTO>>> planesPorRevisar() {
        return ResponseEntity.ok(ApiResponse.ok(seguimientoService.planesPorRevisar()));
    }

    // ── Bitácora ──

    @GetMapping("/{solicitudId}/informes")
    public ResponseEntity<ApiResponse<List<InformeSemanalDTO>>> getInformes(@PathVariable Long solicitudId) {
        return ResponseEntity.ok(ApiResponse.ok(seguimientoService.getInformes(solicitudId)));
    }

    @PutMapping("/{solicitudId}/informes")
    public ResponseEntity<ApiResponse<InformeSemanalDTO>> guardarInforme(@PathVariable Long solicitudId,
                                                                         @Valid @RequestBody InformeSemanalRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Informe guardado", seguimientoService.guardarInforme(solicitudId, req)));
    }

    @DeleteMapping("/informes/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminarInforme(@PathVariable Long id) {
        seguimientoService.eliminarInforme(id);
        return ResponseEntity.ok(ApiResponse.ok("Informe eliminado", null));
    }

    @PostMapping("/informes/{id}/revision")
    public ResponseEntity<ApiResponse<InformeSemanalDTO>> revisarInforme(@PathVariable Long id,
                                                                         @Valid @RequestBody RevisionRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Informe revisado", seguimientoService.revisarInforme(id, req)));
    }

    @GetMapping("/informes/por-revisar")
    public ResponseEntity<ApiResponse<List<InformeSemanalDTO>>> informesPorRevisar() {
        return ResponseEntity.ok(ApiResponse.ok(seguimientoService.informesPorRevisar()));
    }
}
