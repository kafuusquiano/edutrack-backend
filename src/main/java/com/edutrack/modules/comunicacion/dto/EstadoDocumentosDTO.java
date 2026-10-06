package com.edutrack.modules.comunicacion.dto;
// Panel "Documentos de la práctica": qué se entregó y qué pidieron que falta
import java.time.LocalDateTime;
import java.util.List;

public record EstadoDocumentosDTO(List<Requerido> requeridos, List<Pendiente> pendientes) {

    public record Requerido(String tipo, String etiqueta, boolean entregado) {}

    public record Pendiente(Long mensajeId, String tipo, String etiqueta, String canal,
                            String solicitadoPor, LocalDateTime solicitadoEn) {}
}
