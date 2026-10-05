package com.edutrack.security;

import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

/**
 * Verificación de propiedad de recursos ("¿esta solicitud es mía?").
 * Se usa en los services, no en los controllers, para que también aplique
 * cuando EduBot invoca los services directamente.
 */
@Component
public class ControlAcceso {

    /** Usuario autenticado de la petición actual. */
    public Usuario actual() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        if (auth == null || !(auth.getPrincipal() instanceof Usuario u)) {
            throw new UnauthorizedException("Debes iniciar sesión");
        }
        return u;
    }

    /** Rol del usuario autenticado, o null si no hay sesión (no lanza excepción). */
    public Rol rolActualONull() {
        Authentication auth = SecurityContextHolder.getContext().getAuthentication();
        return (auth != null && auth.getPrincipal() instanceof Usuario u) ? u.getRol() : null;
    }

    public boolean esRol(Rol rol) {
        return actual().getRol() == rol;
    }

    /** Lectura de una solicitud y sus horas, documentos y evaluaciones. */
    public void verificarLectura(Solicitud s) {
        Usuario u = actual();
        boolean permitido = switch (u.getRol()) {
            case COORDINADOR -> true;
            case ESTUDIANTE  -> esEstudianteDe(u, s);
            case EMPRESA     -> esEmpresaDe(u, s);
        };
        if (!permitido) throw new UnauthorizedException("No tienes acceso a esta solicitud");
    }

    /** Solo el estudiante dueño de la solicitud. */
    public void verificarEstudianteDe(Solicitud s) {
        if (!esEstudianteDe(actual(), s)) {
            throw new UnauthorizedException("Solo el estudiante de esta práctica puede hacerlo");
        }
    }

    /** Solo la empresa de la solicitud. */
    public void verificarEmpresaDe(Solicitud s) {
        if (!esEmpresaDe(actual(), s)) {
            throw new UnauthorizedException("Solo la empresa de esta práctica puede hacerlo");
        }
    }

    public void verificarMismoUsuario(Long usuarioId) {
        if (!actual().getId().equals(usuarioId)) {
            throw new UnauthorizedException("Solo puedes modificar tu propia cuenta");
        }
    }

    public boolean esUsuarioDeEmpresa(Empresa empresa) {
        Usuario u = actual();
        return empresa != null && empresa.getUsuario() != null
                && empresa.getUsuario().getId().equals(u.getId());
    }

    private boolean esEstudianteDe(Usuario u, Solicitud s) {
        return u.getRol() == Rol.ESTUDIANTE && s.getEstudiante() != null
                && s.getEstudiante().getId().equals(u.getId());
    }

    private boolean esEmpresaDe(Usuario u, Solicitud s) {
        return u.getRol() == Rol.EMPRESA && s.getEmpresa() != null && s.getEmpresa().getUsuario() != null
                && s.getEmpresa().getUsuario().getId().equals(u.getId());
    }
}
