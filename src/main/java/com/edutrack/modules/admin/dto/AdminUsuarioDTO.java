package com.edutrack.modules.admin.dto;
// DTO de una cuenta de la institución para el panel del administrador
import com.edutrack.modules.usuario.service.InvitacionService;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class AdminUsuarioDTO {
    private Long id;
    private String nombre;
    private String email;
    private Rol rol;
    private String empresaNombre;   // empresa a la que pertenece (EMPRESA / SUPERVISOR_EMPRESA)
    private Boolean activo;
    private Boolean pendiente;      // invitado que aún no activó su cuenta
    private LocalDateTime creadoEn;

    public static AdminUsuarioDTO de(Usuario u) {
        return AdminUsuarioDTO.builder()
                .id(u.getId())
                .nombre(u.getNombre())
                .email(u.getEmail())
                .rol(u.getRol())
                .empresaNombre(u.getEmpresa() != null ? u.getEmpresa().getNombre() : null)
                .activo(u.getActivo())
                .pendiente(InvitacionService.esPendiente(u))
                .creadoEn(u.getCreadoEn())
                .build();
    }
}
