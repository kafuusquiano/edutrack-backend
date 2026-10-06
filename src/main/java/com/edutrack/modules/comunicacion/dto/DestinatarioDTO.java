package com.edutrack.modules.comunicacion.dto;
// Estado de un destinatario de un aviso (solo lo ve quien lo envió)
import com.edutrack.modules.comunicacion.entity.AvisoDestinatario;

import java.time.LocalDateTime;

public record DestinatarioDTO(Long usuarioId, String nombre, String carrera,
                              LocalDateTime leidoEn, LocalDateTime completadoEn) {

    public static DestinatarioDTO de(AvisoDestinatario d) {
        return new DestinatarioDTO(d.getUsuario().getId(), d.getUsuario().getNombre(), d.getUsuario().getCarrera(),
                d.getLeidoEn(), d.getCompletadoEn());
    }
}
