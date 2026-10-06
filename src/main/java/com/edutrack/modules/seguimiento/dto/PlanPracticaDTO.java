package com.edutrack.modules.seguimiento.dto;

import com.edutrack.modules.seguimiento.entity.PlanPractica;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class PlanPracticaDTO {
    private Long id;
    private Long solicitudId;
    private String estudianteNombre;
    private String empresaNombre;
    private String objetivos;
    private String actividades;
    private String horario;
    private PlanPractica.Estado estado;
    private String observacion;
    private String actualizadoPor;
    private LocalDateTime actualizadoEn;
    private String revisadoPor;
    private LocalDateTime revisadoEn;

    // Qué puede hacer quien consulta (el frontend muestra u oculta botones)
    private boolean puedeEditar;
    private boolean puedeRevisar;

    public static PlanPracticaDTO de(PlanPractica p, boolean puedeEditar, boolean puedeRevisar) {
        return PlanPracticaDTO.builder()
                .id(p.getId())
                .solicitudId(p.getSolicitud().getId())
                .estudianteNombre(p.getSolicitud().getEstudiante().getNombre())
                .empresaNombre(p.getSolicitud().getEmpresa().getNombre())
                .objetivos(p.getObjetivos())
                .actividades(p.getActividades())
                .horario(p.getHorario())
                .estado(p.getEstado())
                .observacion(p.getObservacion())
                .actualizadoPor(p.getActualizadoPor() != null ? p.getActualizadoPor().getNombre() : null)
                .actualizadoEn(p.getActualizadoEn())
                .revisadoPor(p.getRevisadoPor() != null ? p.getRevisadoPor().getNombre() : null)
                .revisadoEn(p.getRevisadoEn())
                .puedeEditar(puedeEditar)
                .puedeRevisar(puedeRevisar)
                .build();
    }
}
