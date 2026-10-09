package com.edutrack.security;

import com.edutrack.shared.exception.DemasiadasSolicitudesException;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de intentos por clave en una ventana de tiempo (en memoria, por instancia del backend).
 * Se usa para el formulario de contacto, el login, el registro y el envío de códigos por correo.
 */
@Component
public class LimitadorIntentos {

    private final Map<String, Deque<Instant>> intentos = new ConcurrentHashMap<>();

    /** Registra un intento; si ya se alcanzó el máximo en la ventana, lanza 429. */
    public void verificar(String clave, int maximo, Duration ventana, String mensaje) {
        Deque<Instant> registro = registroDe(clave);
        synchronized (registro) {
            purgar(registro, ventana);
            if (registro.size() >= maximo) throw new DemasiadasSolicitudesException(mensaje);
            registro.addLast(Instant.now());
        }
    }

    /** Solo comprueba (no cuenta): para límites de FALLOS, como el login, que se registran aparte. */
    public void comprobar(String clave, int maximo, Duration ventana, String mensaje) {
        Deque<Instant> registro = registroDe(clave);
        synchronized (registro) {
            purgar(registro, ventana);
            if (registro.size() >= maximo) throw new DemasiadasSolicitudesException(mensaje);
        }
    }

    public void registrar(String clave) {
        Deque<Instant> registro = registroDe(clave);
        synchronized (registro) {
            registro.addLast(Instant.now());
        }
    }

    public void limpiar(String clave) {
        intentos.remove(clave);
    }

    // Evita que el mapa crezca sin límite: descarta claves sin actividad en las últimas 24 h
    @Scheduled(fixedRate = 10 * 60 * 1000)
    void descartarAntiguos() {
        Instant limite = Instant.now().minus(Duration.ofHours(24));
        intentos.entrySet().removeIf(e -> {
            synchronized (e.getValue()) {
                return e.getValue().isEmpty() || e.getValue().peekLast().isBefore(limite);
            }
        });
    }

    private Deque<Instant> registroDe(String clave) {
        return intentos.computeIfAbsent(clave, k -> new ArrayDeque<>());
    }

    private void purgar(Deque<Instant> registro, Duration ventana) {
        Instant desde = Instant.now().minus(ventana);
        while (!registro.isEmpty() && registro.peekFirst().isBefore(desde)) registro.pollFirst();
    }
}
