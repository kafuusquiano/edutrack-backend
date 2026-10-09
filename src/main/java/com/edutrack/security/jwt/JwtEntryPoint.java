package com.edutrack.security.jwt;
// Responde 401 cuando token es inválido o ausente
import jakarta.servlet.http.HttpServletRequest;
import com.edutrack.shared.response.RespuestaHttp;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

import java.io.IOException;

@Component
public class JwtEntryPoint implements AuthenticationEntryPoint {
    @Override
    public void commence(HttpServletRequest request,
                         HttpServletResponse response,
                         AuthenticationException authException) throws IOException {
        RespuestaHttp.error(response, HttpServletResponse.SC_UNAUTHORIZED, "No autorizado");
    }
}