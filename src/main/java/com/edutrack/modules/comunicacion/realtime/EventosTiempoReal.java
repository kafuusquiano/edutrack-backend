package com.edutrack.modules.comunicacion.realtime;

import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Component;

import java.util.Collection;
import java.util.Set;

/**
 * Publica eventos para los usuarios conectados por WebSocket (mensaje nuevo, notificación…).
 * Se entregan al confirmarse la transacción: nadie recibe algo que luego se deshizo.
 */
@Component
@RequiredArgsConstructor
public class EventosTiempoReal {

    // Tipos de evento que entiende el frontend
    public static final String MENSAJE            = "MENSAJE";
    public static final String MENSAJE_ACTUALIZADO = "MENSAJE_ACTUALIZADO";
    public static final String LEIDO              = "LEIDO";
    public static final String ESCRIBIENDO        = "ESCRIBIENDO";
    public static final String NOTIFICACION       = "NOTIFICACION";
    public static final String AVISO              = "AVISO";

    /** Evento interno de Spring; lo reenvía DifusorWebSocket. */
    public record Evento(Set<Long> usuarioIds, String tipo, Object datos) {}

    private final ApplicationEventPublisher publisher;

    public void publicar(Collection<Long> usuarioIds, String tipo, Object datos) {
        if (usuarioIds == null || usuarioIds.isEmpty()) return;
        publisher.publishEvent(new Evento(Set.copyOf(usuarioIds), tipo, datos));
    }
}
