package com.edutrack.modules.seguimiento.dto;

import com.edutrack.modules.seguimiento.entity.InformeSemanal;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class InformeSemanalDTO {
    private Long id;
    private Long solicitudId;
    private String estudianteNombre;
    private LocalDate semanaInicio;
    private LocalDate semanaFin;
    private String actividades;
    private String aprendizajes;
    private String dificultades;
    private InformeSemanal.Estado estado;
    private String comentario;
    private String revisadoPor;
    private LocalDateTime revisadoEn;
    private LocalDateTime actualizadoEn;

    public static InformeSemanalDTO de(InformeSemanal i) {
        return InformeSemanalDTO.builder()
                .id(i.getId())
                .solicitudId(i.getSolicitud().getId())
                .estudianteNombre(i.getSolicitud().getEstudiante().getNombre())
                .semanaInicio(i.getSemanaInicio())
                .semanaFin(i.getSemanaInicio().plusDays(6))
                .actividades(i.getActividades())
                .aprendizajes(i.getAprendizajes())
                .dificultades(i.getDificultades())
                .estado(i.getEstado())
                .comentario(i.getComentario())
                .revisadoPor(i.getRevisadoPor() != null ? i.getRevisadoPor().getNombre() : null)
                .revisadoEn(i.getRevisadoEn())
                .actualizadoEn(i.getActualizadoEn())
                .build();
    }
}
