package com.edutrack.modules.comunicacion.service;

import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.modules.comunicacion.entity.CanalConversacion;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Quién participa en cada canal del chat de una práctica y cuándo está abierto:
 *  · COORDINACION: el estudiante y la coordinación (coordinadores y administradores) de su institución.
 *    Abierto desde que el estudiante postula, para resolver documentos antes de la aprobación.
 *  · EMPRESA: el estudiante, el administrador de la empresa y el supervisor asignado.
 *    Abierto desde que la empresa aprueba la práctica.
 * Al terminar la práctica (finalizada, cancelada o rechazada) el chat queda en solo lectura.
 */
@Component
@RequiredArgsConstructor
public class ReglasConversacion {

    private static final Set<EstadoSolicitud> CERRADOS = EnumSet.of(
            EstadoSolicitud.FINALIZADA, EstadoSolicitud.CANCELADA, EstadoSolicitud.RECHAZADA);
    private static final Set<EstadoSolicitud> CON_EMPRESA = EnumSet.of(
            EstadoSolicitud.APROBADA, EstadoSolicitud.EN_CURSO, EstadoSolicitud.FINALIZADA, EstadoSolicitud.CANCELADA);

    private final UsuarioRepository usuarioRepository;

    public boolean disponible(Solicitud s, CanalConversacion canal) {
        return canal == CanalConversacion.COORDINACION || CON_EMPRESA.contains(s.getEstado());
    }

    public boolean soloLectura(Solicitud s) {
        return CERRADOS.contains(s.getEstado());
    }

    public boolean participa(Usuario u, Solicitud s, CanalConversacion canal) {
        if (u.getRol() == null) return false;
        if (esEstudianteDe(u, s)) return true;
        return switch (canal) {
            case COORDINACION -> u.getRol().esCoordinacion();
            case EMPRESA -> (u.getRol() == Rol.EMPRESA && u.getEmpresa() != null
                                && u.getEmpresa().getId().equals(s.getEmpresa().getId()))
                         || (u.getRol() == Rol.SUPERVISOR_EMPRESA && s.getSupervisor() != null
                                && s.getSupervisor().getId().equals(u.getId()));
        };
    }

    /** Del lado de la institución o de la empresa: puede pedir documentos. */
    public boolean esPersonal(Usuario u, Solicitud s, CanalConversacion canal) {
        return participa(u, s, canal) && !esEstudianteDe(u, s);
    }

    public boolean esEstudianteDe(Usuario u, Solicitud s) {
        return u.getRol() == Rol.ESTUDIANTE && s.getEstudiante().getId().equals(u.getId());
    }

    /** 404 si el canal no existe todavía para esta práctica; 403 si el usuario no participa. */
    public void verificarAcceso(Usuario u, Solicitud s, CanalConversacion canal) {
        if (!participa(u, s, canal)) throw new UnauthorizedException("No participas en esta conversación");
        if (!disponible(s, canal)) {
            throw new ResourceNotFoundException("El chat con la empresa se habilita cuando la práctica es aprobada");
        }
    }

    /** Participantes activos (para avisar en tiempo real y mostrar quién está en el chat). */
    public List<Usuario> participantes(Solicitud s, CanalConversacion canal) {
        Map<Long, Usuario> lista = new LinkedHashMap<>();
        lista.put(s.getEstudiante().getId(), s.getEstudiante());
        List<Usuario> personal = switch (canal) {
            case COORDINACION -> usuarioRepository.findByInstitucionIdAndRolInAndActivoTrue(
                    s.getInstitucionId(), List.of(Rol.COORDINADOR, Rol.ADMIN_INSTITUCION));
            case EMPRESA -> {
                var empresa = usuarioRepository.findByEmpresaIdAndRol(s.getEmpresa().getId(), Rol.EMPRESA);
                yield s.getSupervisor() == null ? empresa
                        : java.util.stream.Stream.concat(empresa.stream(), java.util.stream.Stream.of(s.getSupervisor())).toList();
            }
        };
        personal.stream().filter(u -> Boolean.TRUE.equals(u.getActivo())).forEach(u -> lista.putIfAbsent(u.getId(), u));
        return List.copyOf(lista.values());
    }
}
