package com.edutrack.modules.admin.service;
// Administración de la institución: cuentas (invitar, activar/desactivar) y configuración
import com.edutrack.shared.exception.BadRequestException;
import org.springframework.transaction.annotation.Transactional;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.modules.admin.dto.AdminUsuarioDTO;
import com.edutrack.modules.admin.dto.InvitarUsuarioDTO;
import com.edutrack.modules.usuario.service.InvitacionService;
import com.edutrack.modules.institucion.dto.InstitucionDTO;
import com.edutrack.modules.institucion.dto.InstitucionRequestDTO;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.api.UsuarioApi;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Set;

// Cada operación es atómica: si un paso falla (p. ej. al emitir la constancia o notificar),
// no quedan cambios a medias en la base de datos
@Transactional
@Service
@RequiredArgsConstructor
public class AdminService {

    // El administrador solo invita personal de la institución; empresas y estudiantes se registran solos
    private static final Set<Rol> ROLES_INVITABLES = Set.of(Rol.COORDINADOR, Rol.ADMIN_INSTITUCION);

    private final UsuarioApi  usuarioApi;
    private final InvitacionService  invitacionService;
    private final InstitucionService institucionService;
    private final ControlAcceso      controlAcceso;

    /** Todas las cuentas de la institución (el filtro de institución lo aplica Hibernate). */
    public List<AdminUsuarioDTO> listarUsuarios() {
        return usuarioApi.findAll().stream()
                .sorted(Comparator.comparing((Usuario u) -> u.getRol() == null ? "" : u.getRol().name())
                        .thenComparing(Usuario::getNombre, String.CASE_INSENSITIVE_ORDER))
                .map(AdminUsuarioDTO::de)
                .toList();
    }

    public AdminUsuarioDTO invitar(InvitarUsuarioDTO dto) {
        if (!ROLES_INVITABLES.contains(dto.getRol())) {
            throw new BadRequestException("Solo puedes invitar coordinadores o administradores");
        }
        Institucion institucion = institucionService.getById(controlAcceso.actual().getInstitucionId());
        Usuario invitado = invitacionService.invitar(
                dto.getNombre(), dto.getEmail(), dto.getRol(), null, institucion.getNombre());
        return AdminUsuarioDTO.de(invitado);
    }

    /** Activa o desactiva cualquier cuenta de la institución, salvo la propia y las invitaciones pendientes. */
    public AdminUsuarioDTO toggleActivo(Long usuarioId) {
        if (controlAcceso.actual().getId().equals(usuarioId)) {
            throw new BadRequestException("No puedes desactivar tu propia cuenta");
        }
        Usuario usuario = usuarioApi.findById(usuarioId)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        if (InvitacionService.esPendiente(usuario)) {
            throw new BadRequestException("La cuenta aún no fue activada desde la invitación");
        }
        usuario.setActivo(!usuario.getActivo());
        return AdminUsuarioDTO.de(usuarioApi.save(usuario));
    }

    public InstitucionDTO getInstitucion() {
        return InstitucionDTO.de(institucionService.getById(controlAcceso.actual().getInstitucionId()));
    }

    public InstitucionDTO actualizarInstitucion(InstitucionRequestDTO dto) {
        return InstitucionDTO.de(institucionService.actualizar(
                controlAcceso.actual().getInstitucionId(), dto.getNombre(), dto.getHorasRequeridas()));
    }
}
