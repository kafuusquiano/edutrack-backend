package com.edutrack.security;

import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.MediaType;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;

import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Las cuentas PLATAFORMA trabajan sin institución en contexto (ven todas las instituciones),
 * así que solo pueden usar el panel de plataforma y su propia cuenta. Cualquier otra ruta
 * responde 403: ningún endpoint de prácticas, estudiantes o empresas queda expuesto por error.
 */

public class FiltroPlataforma extends OncePerRequestFilter {

    private static final List<String> PERMITIDAS = List.of(
            "/api/plataforma/",
            "/api/auth/",
            "/api/public/",
            "/api/usuarios/perfil",
            "/api/usuarios/solicitar-codigo-password",
            "/api/usuarios/cambiar-password",
            "/api/usuarios/toggle-2fa",
            "/api/privacidad/",
            "/api/notificaciones",
            "/ws");

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth != null && auth.getPrincipal() instanceof Usuario u && u.getRol() == Rol.PLATAFORMA) {
            String ruta = request.getRequestURI();
            if (PERMITIDAS.stream().noneMatch(ruta::startsWith)) {
                response.setStatus(HttpServletResponse.SC_FORBIDDEN);
                response.setContentType(MediaType.APPLICATION_JSON_VALUE);
                response.setCharacterEncoding("UTF-8");
                response.getWriter().write("{\"success\":false,\"message\":\"La cuenta de plataforma solo administra instituciones\"}");
                return;
            }
        }
        chain.doFilter(request, response);
    }
}
