package com.edutrack.modules.reporte.dto;
// DTO de indicadores para el dashboard
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class ReporteDTO {
    private Long total;
    private Long pendientes;
    private Long aprobadas;
    private Long enCurso;
    private Long finalizadas;
    private Long rechazadas;
    private Long convenios;
    private Long porVencer;
    private Double horasProm;
}