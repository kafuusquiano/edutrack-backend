package com.edutrack.security.jwt;

import com.edutrack.common.tenant.TenantContext;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.institucion.repository.InstitucionRepository;
import com.edutrack.security.UserDetailsServiceImpl;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Date;

/**
 * Valida un JWT y devuelve su usuario. Lo usan la API (JwtAuthFilter) y el chat (WebSocket),
 * así que ambos aplican las mismas reglas.
 */
@Component
@RequiredArgsConstructor
public class AutenticadorJwt {

    private final JwtUtils jwtUtils;
    private final UserDetailsServiceImpl userDetailsService;
    private final InstitucionRepository institucionRepository;

    /**
     * Usuario del token, o null si no es válido. Deja en TenantContext la institución del token
     * (quien llama debe limpiarlo al terminar).
     */
    public UserDetails autenticar(String token) {
        // Tokens sin institución (anteriores a multi-institución) no autentican: obliga a re-login
        Long institucionId = jwtUtils.validateToken(token) ? jwtUtils.getInstitucionIdFromToken(token) : null;
        if (institucionId == null) return null;
        // A partir de aquí toda consulta JPA queda filtrada por la institución del token
        TenantContext.set(institucionId);

        UserDetails userDetails;
        try {
            // Solo encuentra al usuario si pertenece a la institución del token
            userDetails = userDetailsService.loadUserByUsername(jwtUtils.getEmailFromToken(token));
        } catch (UsernameNotFoundException e) {
            return null;
        }
        // Cuenta desactivada: pierde el acceso al instante aunque su token siga vigente
        if (!userDetails.isEnabled()) return null;
        // Institución suspendida por la plataforma: también corta las sesiones ya abiertas
        if (!institucionRepository.findById(institucionId).map(i -> Boolean.TRUE.equals(i.getActiva())).orElse(false)) {
            return null;
        }
        // Token emitido antes de cambiar o recuperar la contraseña: esa sesión quedó cerrada
        Date emitido = jwtUtils.getEmisionFromToken(token);
        if (userDetails instanceof Usuario u && u.getPasswordCambiadoEn() != null && emitido != null) {
            Instant cambio = u.getPasswordCambiadoEn().atZone(ZoneId.systemDefault()).toInstant()
                    .truncatedTo(ChronoUnit.SECONDS);   // el JWT guarda la emisión en segundos
            if (emitido.toInstant().isBefore(cambio)) return null;
        }
        // La plataforma administra todas las instituciones: su sesión no se limita a una (ver FiltroPlataforma)
        if (userDetails instanceof Usuario u && u.getRol() == Rol.PLATAFORMA) TenantContext.clear();
        return userDetails;
    }
}
