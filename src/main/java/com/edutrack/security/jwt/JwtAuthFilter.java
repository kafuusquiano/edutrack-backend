package com.edutrack.security.jwt;
// Filtro: valida JWT en cada request y establece contexto
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.shared.tenant.TenantContext;
import org.slf4j.MDC;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final AutenticadorJwt autenticador;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        try {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                UserDetails userDetails = autenticador.autenticar(header.substring(7));
                if (userDetails != null) {
                    UsernamePasswordAuthenticationToken auth =
                            new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
                    auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
                    SecurityContextHolder.getContext().setAuthentication(auth);
                    // Contexto para los logs de esta petición (id y rol, nunca el correo); FiltroCorrelacion lo limpia
                    if (userDetails instanceof Usuario u) {
                        MDC.put("usuarioId", String.valueOf(u.getId()));
                        MDC.put("rol", String.valueOf(u.getRol()));
                    }
                    if (TenantContext.get() != null) MDC.put("institucionId", String.valueOf(TenantContext.get()));
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }
}
