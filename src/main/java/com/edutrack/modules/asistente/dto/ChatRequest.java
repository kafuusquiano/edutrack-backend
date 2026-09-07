package com.edutrack.modules.asistente.dto;

import lombok.Data;
import java.util.List;

@Data
public class ChatRequest {
    private List<MensajeDTO> historial;
    private String mensaje;

    @Data
    public static class MensajeDTO {
        private String rol;    // "user" o "model"
        private String texto;
    }
}