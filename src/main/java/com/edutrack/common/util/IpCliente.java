package com.edutrack.common.util;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

/**
 * IP del cliente de la petición actual. Detrás del proxy de Railway llega en X-Forwarded-For.
 * Se toma el ÚLTIMO valor, el que añade el proxy: los anteriores los puede escribir el propio
 * cliente, y con ellos podría cambiar de "IP" en cada petición para saltarse los límites.
 */
public final class IpCliente {

    private IpCliente() {}

    public static String actual() {
        if (!(RequestContextHolder.getRequestAttributes() instanceof ServletRequestAttributes attrs)) {
            return "desconocida";
        }
        return de(attrs.getRequest());
    }

    public static String de(HttpServletRequest request) {
        String reenviada = request.getHeader("X-Forwarded-For");
        if (reenviada == null || reenviada.isBlank()) return request.getRemoteAddr();
        String[] saltos = reenviada.split(",");
        return saltos[saltos.length - 1].trim();
    }
}
