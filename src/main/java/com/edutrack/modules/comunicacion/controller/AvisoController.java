package com.edutrack.modules.comunicacion.controller;
// Bandeja de avisos: enviar (coordinación, empresa, supervisor) y recibir (estudiantes)
import com.edutrack.shared.response.ApiResponse;
import com.edutrack.modules.comunicacion.dto.AvisoDTO;
import com.edutrack.modules.comunicacion.dto.AvisoRequest;
import com.edutrack.modules.comunicacion.dto.DestinatarioDTO;
import com.edutrack.modules.comunicacion.dto.OpcionesAvisoDTO;
import com.edutrack.modules.comunicacion.service.AvisoService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;

@RestController
@RequestMapping("/api/avisos")
@RequiredArgsConstructor
public class AvisoController {

    private final AvisoService avisoService;

    // ── Quien envía ──

    @PreAuthorize("hasAuthority('AVISO_ENVIAR')")
    @GetMapping("/opciones")
    public ResponseEntity<ApiResponse<OpcionesAvisoDTO>> opciones() {
        return ResponseEntity.ok(ApiResponse.ok(avisoService.opciones()));
    }

    // Multipart: "datos" (JSON del aviso) + "archivos" (hasta 5 adjuntos, opcionales)
    @PreAuthorize("hasAuthority('AVISO_ENVIAR')")
    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ApiResponse<AvisoDTO>> crear(
            @Valid @RequestPart("datos") AvisoRequest datos,
            @RequestPart(value = "archivos", required = false) List<MultipartFile> archivos) {
        return ResponseEntity.ok(ApiResponse.ok("Aviso enviado", avisoService.crear(datos, archivos)));
    }

    @PreAuthorize("hasAuthority('AVISO_ENVIAR')")
    @GetMapping("/enviados")
    public ResponseEntity<ApiResponse<List<AvisoDTO>>> enviados() {
        return ResponseEntity.ok(ApiResponse.ok(avisoService.enviados()));
    }

    @PreAuthorize("hasAuthority('AVISO_ENVIAR')")
    @GetMapping("/{id}/destinatarios")
    public ResponseEntity<ApiResponse<List<DestinatarioDTO>>> destinatarios(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(avisoService.destinatarios(id)));
    }

    @PreAuthorize("hasAuthority('AVISO_ENVIAR')")
    @DeleteMapping("/{id}")
    public ResponseEntity<ApiResponse<Void>> eliminar(@PathVariable Long id) {
        avisoService.eliminar(id);
        return ResponseEntity.ok(ApiResponse.ok("Aviso retirado", null));
    }

    // ── Quien recibe ──

    @GetMapping("/recibidos")
    public ResponseEntity<ApiResponse<List<AvisoDTO>>> recibidos() {
        return ResponseEntity.ok(ApiResponse.ok(avisoService.recibidos()));
    }

    @GetMapping("/recibidos/no-leidos")
    public ResponseEntity<ApiResponse<Long>> noLeidos() {
        return ResponseEntity.ok(ApiResponse.ok(avisoService.noLeidos()));
    }

    @PatchMapping("/{id}/leer")
    public ResponseEntity<ApiResponse<Void>> leer(@PathVariable Long id) {
        avisoService.marcarLeido(id);
        return ResponseEntity.ok(ApiResponse.ok("Aviso leído", null));
    }

    @PatchMapping("/{id}/completar")
    public ResponseEntity<ApiResponse<AvisoDTO>> completar(@PathVariable Long id,
                                                           @RequestParam(defaultValue = "true") boolean hecho) {
        return ResponseEntity.ok(ApiResponse.ok(avisoService.marcarCompletado(id, hecho)));
    }
}
