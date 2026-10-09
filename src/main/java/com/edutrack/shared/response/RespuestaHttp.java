package com.edutrack.shared.response;

import jakarta.servlet.http.HttpServletResponse;

import java.io.IOException;
import java.time.LocalDateTime;

/**
 * Error con el mismo formato que ApiResponse para los filtros de seguridad (401 y 403), que responden
 * antes de llegar a un controller: así el frontend siempre recibe { success, message, data, timestamp }.
 */
public final class RespuestaHttp {

    private RespuestaHttp() {}

    /** @param mensaje texto fijo del sistema (no datos del usuario: no se escapa) */
    public static void error(HttpServletResponse response, int status, String mensaje) throws IOException {
        response.setStatus(status);
        response.setContentType("application/json");
        response.setCharacterEncoding("UTF-8");
        response.getWriter().write("{\"success\":false,\"message\":\"" + mensaje
                + "\",\"data\":null,\"timestamp\":\"" + LocalDateTime.now() + "\"}");
    }
}
