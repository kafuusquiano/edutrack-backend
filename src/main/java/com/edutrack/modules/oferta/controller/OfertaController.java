package com.edutrack.modules.oferta.controller;
// Ofertas de prácticas (los permisos por rol los verifica OfertaService)
import com.edutrack.common.response.ApiResponse;
import com.edutrack.modules.oferta.dto.OfertaDTO;
import com.edutrack.modules.oferta.dto.OfertaRequest;
import com.edutrack.modules.oferta.service.OfertaService;
import com.edutrack.modules.solicitud.dto.SolicitudDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/ofertas")
@RequiredArgsConstructor
public class OfertaController {

    private final OfertaService ofertaService;

    @GetMapping
    public ResponseEntity<ApiResponse<List<OfertaDTO>>> listar() {
        return ResponseEntity.ok(ApiResponse.ok(ofertaService.listar()));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<OfertaDTO>> create(@Valid @RequestBody OfertaRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Oferta publicada", ofertaService.crear(req)));
    }

    @PutMapping("/{id}")
    public ResponseEntity<ApiResponse<OfertaDTO>> update(@PathVariable Long id, @Valid @RequestBody OfertaRequest req) {
        return ResponseEntity.ok(ApiResponse.ok("Oferta actualizada", ofertaService.editar(id, req)));
    }

    @PatchMapping("/{id}/cerrar")
    public ResponseEntity<ApiResponse<OfertaDTO>> cerrar(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok("Oferta cerrada", ofertaService.cerrar(id)));
    }

    @PostMapping("/{id}/postular")
    public ResponseEntity<ApiResponse<SolicitudDTO>> postular(@PathVariable Long id,
                                                              @RequestBody(required = false) Map<String, String> body) {
        return ResponseEntity.ok(ApiResponse.ok("Postulación enviada: la coordinación la revisará",
                ofertaService.postular(id, body != null ? body.get("mensaje") : null)));
    }

    @GetMapping("/{id}/postulantes")
    public ResponseEntity<ApiResponse<List<SolicitudDTO>>> postulantes(@PathVariable Long id) {
        return ResponseEntity.ok(ApiResponse.ok(ofertaService.postulantes(id)));
    }
}
