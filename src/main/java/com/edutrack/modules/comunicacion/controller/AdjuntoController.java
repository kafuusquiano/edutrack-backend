package com.edutrack.modules.comunicacion.controller;
// Contenido de un adjunto (privado): solo para el autor, los destinatarios del aviso o los participantes del chat
import com.edutrack.modules.comunicacion.service.AdjuntoService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/adjuntos")
@RequiredArgsConstructor
public class AdjuntoController {

    private final AdjuntoService adjuntoService;

    @GetMapping("/{id}/archivo")
    public ResponseEntity<byte[]> descargar(@PathVariable Long id) {
        return adjuntoService.descargar(id).respuesta();
    }
}
