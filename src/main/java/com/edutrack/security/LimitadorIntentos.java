package com.edutrack.security;

import com.edutrack.common.exception.DemasiadasSolicitudesException;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Límite de intentos por clave en una ventana de tiempo (en memoria, por instancia del backend).
 * Reutilizable: formulario de contacto hoy; login y registro más adelante.
 */
@Component
public class LimitadorIntentos {

    private final Map<String, Deque<Instant>> intentos = new ConcurrentHashMap<>();

    /** Registra un intento; si se supera el máximo en la ventana lanza 429 con el mensaje indicado. */
    public void verificar(String clave, int maximo, Duration ventana, String mensaje) {
        Instant ahora = Instant.now();
        Deque<Instant> registro = intentos.computeIfAbsent(clave, k -> new ArrayDeque<>());
        synchronized (registro) {
            while (!registro.isEmpty() && registro.peekFirst().isBefore(ahora.minus(ventana))) {
                registro.pollFirst();
            }
            if (registro.size() >= maximo) {
                throw new DemasiadasSolicitudesException(mensaje);
            }
            registro.addLast(ahora);
        }
    }
}
