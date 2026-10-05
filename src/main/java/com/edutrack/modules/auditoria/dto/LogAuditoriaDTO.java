package com.edutrack.modules.auditoria.dto;
// DTO de registro de auditoría (respuesta)
import com.edutrack.modules.auditoria.entity.LogAuditoria;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class LogAuditoriaDTO {
    private Long id;
    private String usuario;
    private String accion;
    private String entidad;
    private String detalle;
    private String ip;
    private LocalDateTime fecha;

    public static LogAuditoriaDTO de(LogAuditoria l) {
        return LogAuditoriaDTO.builder()
                .id(l.getId())
                .usuario(l.getUsuario())
                .accion(l.getAccion())
                .entidad(l.getEntidad())
                .detalle(l.getDetalle())
                .ip(l.getIp())
                .fecha(l.getFecha())
                .build();
    }
}
