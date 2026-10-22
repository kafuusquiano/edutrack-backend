package com.edutrack.modules.asistente.dto;

import lombok.Data;
import java.util.List;

@Data
public class ChatRequest {
    private List<MensajeDTO> historial;
    private String mensaje;
    private Boolean voz;   // true en el modo conversación: la respuesta se leerá en voz alta

    @Data
    public static class MensajeDTO {
        private String rol;    // "user" o "model"
        private String texto;
    }
}