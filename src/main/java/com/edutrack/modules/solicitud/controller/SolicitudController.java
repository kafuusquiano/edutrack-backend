package com.edutrack.modules.solicitud.controller;
// Endpoints del flujo de solicitud de prácticas
import com.edutrack.common.response.ApiResponse;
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

    @GetMapping
    public ResponseEntity<ApiResponse<List<SolicitudDTO>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(solicitudService.getAll()));
    }

    @GetMapping("/mis-solicitudes")
    public ResponseEntity<ApiResponse<List<SolicitudDTO>>> getMias(@AuthenticationPrincipal UserDetails u) {
        return ResponseEntity.ok(ApiResponse.ok(solicitudService.getMisSolicitudes(u.getUsername())));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<SolicitudDTO>> create(
            @Valid @RequestBody SolicitudRequestDTO dto,
            @AuthenticationPrincipal UserDetails u) {
        return ResponseEntity.ok(ApiResponse.ok("Solicitud creada", solicitudService.create(dto, u.getUsername())));
    }

    @PatchMapping("/{id}/estado")
    public ResponseEntity<ApiResponse<SolicitudDTO>> updateEstado(
            @PathVariable Long id,
            @RequestBody Map<String, String> body,
            @AuthenticationPrincipal UserDetails u) {
        return ResponseEntity.ok(ApiResponse.ok(solicitudService.updateEstado(id, body, u.getUsername())));
    }
}