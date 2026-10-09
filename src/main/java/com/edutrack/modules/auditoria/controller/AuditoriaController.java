package com.edutrack.modules.auditoria.controller;

import com.edutrack.shared.response.ApiResponse;
import com.edutrack.modules.auditoria.dto.LogAuditoriaDTO;
import org.springframework.security.access.prepost.PreAuthorize;
import com.edutrack.modules.auditoria.entity.LogAuditoria;
import com.edutrack.modules.auditoria.service.AuditoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@PreAuthorize("hasAuthority('AUDITORIA_VER')")
@RequestMapping("/api/auditoria")
@RequiredArgsConstructor
public class AuditoriaController {

    private final AuditoriaService auditoriaService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<LogAuditoriaDTO>>> getAll() {
        return ResponseEntity.ok(ApiResponse.ok(auditoriaService.getAll()));
    }

    @GetMapping("/usuario/{usuario}")
    public ResponseEntity<ApiResponse<List<LogAuditoriaDTO>>> getByUsuario(
            @PathVariable String usuario) {
        return ResponseEntity.ok(ApiResponse.ok(
                auditoriaService.getByUsuario(usuario)));
    }

    @GetMapping("/entidad/{entidad}")
    public ResponseEntity<ApiResponse<List<LogAuditoriaDTO>>> getByEntidad(
            @PathVariable String entidad) {
        return ResponseEntity.ok(ApiResponse.ok(
                auditoriaService.getByEntidad(entidad)));
    }
}