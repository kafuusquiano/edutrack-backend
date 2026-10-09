package com.edutrack.modules.empresa.dto;
// DTO de un usuario de la empresa (supervisor) para su gestión
import com.edutrack.modules.usuario.service.InvitacionService;
import com.edutrack.modules.usuario.entity.Usuario;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class MiembroEmpresaDTO {
    private Long id;
    private String nombre;
    private String email;
    private Boolean activo;
    private Boolean pendiente;   // invitado que aún no activó su cuenta

    public static MiembroEmpresaDTO de(Usuario u) {
        return MiembroEmpresaDTO.builder()
                .id(u.getId())
                .nombre(u.getNombre())
                .email(u.getEmail())
                .activo(u.getActivo())
                .pendiente(InvitacionService.esPendiente(u))
                .build();
    }
}
