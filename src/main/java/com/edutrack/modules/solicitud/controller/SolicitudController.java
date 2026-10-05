package com.edutrack.modules.solicitud.controller;
// Endpoints del flujo de solicitud de prácticas
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.solicitud.dto.AsignarSupervisorDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.solicitud.dto.SolicitudDTO;
import com.edutrack.modules.solicitud.dto.SolicitudRequestDTO;
import com.edutrack.modules.solicitud.service.SolicitudService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/solicitudes")
@RequiredArgsConstructor
public class SolicitudController {

    private final SolicitudService solicitudService;

    @PreAuthorize("hasAuthority('SOLICITUD_VER_TODAS')")
    @GetMapping
    public ResponseEntity<ApiResponse<List<SolicitudDTO>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(solicitudService.getAll()));
    }

    @GetMapping("/mis-solicitudes")
    public ResponseEntity<ApiResponse<List<SolicitudDTO>>> getMias(@AuthenticationPrincipal UserDetails u) {
        return ResponseEntity.ok(ApiResponse.ok(solicitudService.getMisSolicitudes(u.getUsername())));
    }

    @PreAuthorize("hasAuthority('SOLICITUD_CREAR')")
    @PostMapping
    public ResponseEntity<ApiResponse<SolicitudDTO>> create(
            @Valid @RequestBody SolicitudRequestDTO dto,
            @AuthenticationPrincipal UserDetails u) {
        return ResponseEntity.ok(ApiResponse.ok("Solicitud creada", solicitudService.create(dto, u.getUsername())));
    }

    @PreAuthorize("hasAuthority('SOLICITUD_CAMBIAR_ESTADO')")
    @PatchMapping("/{id}/estado")
    public ResponseEntity<ApiResponse<SolicitudDTO>> updateEstado(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserDetails u) {
        return ResponseEntity.ok(ApiResponse.ok(solicitudService.updateEstado(id, body, u.getUsername())));
    }

    @PreAuthorize("hasAuthority('EMPRESA_PROPIA')")
    @PatchMapping("/{id}/supervisor")
    public ResponseEntity<ApiResponse<SolicitudDTO>> asignarSupervisor(
            @PathVariable Long id,
            @RequestBody AsignarSupervisorDTO dto) {
        return ResponseEntity.ok(ApiResponse.ok("Supervisor asignado",
                solicitudService.asignarSupervisor(id, dto.getSupervisorId())));
    }
}