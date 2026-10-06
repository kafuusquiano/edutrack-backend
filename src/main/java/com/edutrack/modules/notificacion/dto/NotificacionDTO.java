package com.edutrack.modules.notificacion.dto;
// DTO de notificación (respuesta): sin el usuario destinatario
import com.edutrack.modules.notificacion.entity.Notificacion;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class NotificacionDTO {
    private Long id;
    private String titulo;
    private String mensaje;
    private String tipo;
    private String enlace;
    private Boolean leida;
    private LocalDateTime creadoEn;

    public static NotificacionDTO de(Notificacion n) {
        return NotificacionDTO.builder()
                .id(n.getId())
                .titulo(n.getTitulo())
                .mensaje(n.getMensaje())
                .tipo(n.getTipo())
                .enlace(n.getEnlace())
                .leida(n.getLeida())
                .creadoEn(n.getCreadoEn())
                .build();
    }
}
