package com.edutrack.security.jwt;
// Filtro: valida JWT en cada request y establece contexto
import com.edutrack.common.tenant.TenantContext;
import java.time.temporal.ChronoUnit;
import java.time.ZoneId;
import java.time.Instant;
import java.util.Date;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.UserDetailsServiceImpl;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;

@Component
@RequiredArgsConstructor
public class JwtAuthFilter extends OncePerRequestFilter {

    private final JwtUtils jwtUtils;
    private final UserDetailsServiceImpl userDetailsService;

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain filterChain)
            throws ServletException, IOException {

        try {
            String header = request.getHeader("Authorization");
            if (header != null && header.startsWith("Bearer ")) {
                String token = header.substring(7);
                // Tokens sin institución (anteriores a multi-institución) no autentican: obliga a re-login
                Long institucionId = jwtUtils.validateToken(token) ? jwtUtils.getInstitucionIdFromToken(token) : null;
                if (institucionId != null) {
                    // A partir de aquí toda consulta JPA queda filtrada por la institución del token
                    TenantContext.set(institucionId);
                    autenticar(jwtUtils.getEmailFromToken(token), jwtUtils.getEmisionFromToken(token), request);
                }
            }
            filterChain.doFilter(request, response);
        } finally {
            TenantContext.clear();
        }
    }

    private void autenticar(String email, Date emitido, HttpServletRequest request) {
        UserDetails userDetails;
        try {
            // Solo encuentra al usuario si pertenece a la institución del token
            userDetails = userDetailsService.loadUserByUsername(email);
        } catch (UsernameNotFoundException e) {
            return;
        }
        // Cuenta desactivada: pierde el acceso al instante aunque su token siga vigente
        if (!userDetails.isEnabled()) return;
        // Token emitido antes de cambiar o recuperar la contraseña: esa sesión quedó cerrada
        if (userDetails instanceof Usuario u && u.getPasswordCambiadoEn() != null && emitido != null) {
            Instant cambio = u.getPasswordCambiadoEn().atZone(ZoneId.systemDefault()).toInstant()
                    .truncatedTo(ChronoUnit.SECONDS);   // el JWT guarda la emisión en segundos
            if (emitido.toInstant().isBefore(cambio)) return;
        }
        UsernamePasswordAuthenticationToken auth =
                new UsernamePasswordAuthenticationToken(userDetails, null, userDetails.getAuthorities());
        auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
        SecurityContextHolder.getContext().setAuthentication(auth);
    }
}