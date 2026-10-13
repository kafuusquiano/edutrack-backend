package com.edutrack.modules.comunicacion.dto;
// Estado de un destinatario de un aviso (solo lo ve quien lo envió). Rol y empresa: el aviso puede llegar a
// estudiantes, cuentas de empresa y supervisores.
import com.edutrack.modules.comunicacion.entity.AvisoDestinatario;
import com.edutrack.modules.usuario.entity.Usuario;

import java.time.LocalDateTime;

public record DestinatarioDTO(Long usuarioId, String nombre, String carrera, String rol, String empresa,
                              LocalDateTime leidoEn, LocalDateTime completadoEn) {

    public static DestinatarioDTO de(AvisoDestinatario d) {
        Usuario u = d.getUsuario();
        return new DestinatarioDTO(u.getId(), u.getNombre(), u.getCarrera(),
                u.getRol() != null ? u.getRol().name() : null,
                u.getEmpresa() != null ? u.getEmpresa().getNombre() : null,
                d.getLeidoEn(), d.getCompletadoEn());
    }
}
