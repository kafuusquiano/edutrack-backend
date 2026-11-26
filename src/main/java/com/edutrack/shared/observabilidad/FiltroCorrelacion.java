package com.edutrack.shared.observabilidad;

import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.extern.slf4j.Slf4j;
import org.slf4j.MDC;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Primer filtro de cada petición HTTP. Le asigna un identificador (requestId) que acompaña a todas las líneas de
 * log que esa petición produce, lo devuelve en la cabecera X-Request-Id y, al terminar, escribe una línea de acceso
 * con método, ruta, estado y duración. El nivel de esa línea sigue al estado: INFO (2xx/3xx), WARN (4xx) y
 * ERROR (5xx), para que el monitoreo filtre por nivel sin leer el texto.
 *
 * Los datos del usuario (usuarioId, rol) los agrega JwtAuthFilter al MDC; este filtro limpia todo al salir, porque
 * los hilos del servidor se reutilizan entre peticiones.
 */
@Slf4j
@Component
@Order(Ordered.HIGHEST_PRECEDENCE)
public class FiltroCorrelacion extends OncePerRequestFilter {

    public static final String CABECERA = "X-Request-Id";
    public static final String MDC_REQUEST_ID = "requestId";

    // Un X-Request-Id recibido solo se acepta si es corto y sin caracteres raros (evita inyectar texto en el log)
    private static final Pattern ID_VALIDO = Pattern.compile("[A-Za-z0-9._-]{8,64}");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String recibido = request.getHeader(CABECERA);
        String requestId = recibido != null && ID_VALIDO.matcher(recibido).matches()
                ? recibido
                : UUID.randomUUID().toString().substring(0, 8);
        MDC.put(MDC_REQUEST_ID, requestId);
        response.setHeader(CABECERA, requestId);

        long inicio = System.nanoTime();
        try {
            chain.doFilter(request, response);
        } finally {
            long ms = (System.nanoTime() - inicio) / 1_000_000;
            registrarAcceso(request, response.getStatus(), ms);
            MDC.clear();
        }
    }

    private void registrarAcceso(HttpServletRequest request, int estado, long ms) {
        String ruta = request.getRequestURI();
        // El chequeo de salud llega cada pocos minutos (UptimeRobot, GitHub Actions): solo se registra si falla
        if (ruta.startsWith("/actuator") && estado < 500) return;
        MDC.put("http.method", request.getMethod());
        MDC.put("http.status", String.valueOf(estado));
        MDC.put("duracionMs", String.valueOf(ms));
        if (estado >= 500) {
            log.error("{} {} -> {} en {} ms", request.getMethod(), ruta, estado, ms);
        } else if (estado >= 400) {
            log.warn("{} {} -> {} en {} ms", request.getMethod(), ruta, estado, ms);
        } else {
            log.info("{} {} -> {} en {} ms", request.getMethod(), ruta, estado, ms);
        }
    }
}
