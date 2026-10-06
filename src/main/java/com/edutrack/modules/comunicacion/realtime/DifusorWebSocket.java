package com.edutrack.modules.comunicacion.realtime;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Map;

// Entrega cada evento en la cola privada de cada destinatario: /user/queue/eventos
@Component
@RequiredArgsConstructor
@Slf4j
public class DifusorWebSocket {

    public static final String COLA = "/queue/eventos";
    /** Lo que se suscribe el navegador; Spring lo traduce a la cola de esa sesión. */
    public static final String COLA_USUARIO = "/user" + COLA;

    private final SimpMessagingTemplate mensajeria;

    // fallbackExecution: también si se publica fuera de una transacción (p. ej. "escribiendo…")
    @TransactionalEventListener(fallbackExecution = true)
    public void difundir(EventosTiempoReal.Evento evento) {
        Map<String, Object> carga = Map.of("tipo", evento.tipo(), "datos", evento.datos());
        for (Long usuarioId : evento.usuarioIds()) {
            try {
                // El "usuario" de la sesión WebSocket es su id (ver AutenticacionWebSocket)
                mensajeria.convertAndSendToUser(usuarioId.toString(), COLA, carga);
            } catch (Exception e) {
                log.debug("No se pudo entregar el evento {} al usuario {}: {}", evento.tipo(), usuarioId, e.getMessage());
            }
        }
    }
}
