package com.edutrack.modules.comunicacion.controller;
// Mensajes STOMP del navegador (destino /app/escribiendo): solo "escribiendo…"; todo lo demás va por la API
import com.edutrack.modules.comunicacion.entity.CanalConversacion;
import com.edutrack.modules.comunicacion.service.ConversacionService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.stereotype.Controller;

@Controller
@RequiredArgsConstructor
@Slf4j
public class EscribiendoController {

    public record Escribiendo(Long solicitudId, CanalConversacion canal) {}

    private final ConversacionService conversacionService;

    @MessageMapping("/escribiendo")
    public void escribiendo(Escribiendo datos) {
        if (datos == null || datos.solicitudId() == null || datos.canal() == null) return;
        try {
            conversacionService.escribiendo(datos.solicitudId(), datos.canal());
        } catch (RuntimeException e) {
            log.debug("Evento escribiendo descartado: {}", e.getMessage());
        }
    }
}
