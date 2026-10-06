package com.edutrack.modules.evaluacion.dto;
// DTO de evaluación (respuesta): sin la solicitud anidada
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class EvaluacionResponseDTO {
    private Long id;
    private Long solicitudId;
    private TipoEvaluacion tipo;
    private Integer puntualidad;
    private Integer responsabilidad;
    private Integer trabajoEquipo;
    private Integer conocimientos;
    private Integer comunicacion;
    private Double puntajePromedio;
    private String comentario;
    private Integer recomendaria;
    private LocalDateTime creadoEn;

    public static EvaluacionResponseDTO de(Evaluacion e) {
        return EvaluacionResponseDTO.builder()
                .id(e.getId())
                .solicitudId(e.getSolicitud() != null ? e.getSolicitud().getId() : null)
                .tipo(e.getTipo())
                .puntualidad(e.getPuntualidad())
                .responsabilidad(e.getResponsabilidad())
                .trabajoEquipo(e.getTrabajoEquipo())
                .conocimientos(e.getConocimientos())
                .comunicacion(e.getComunicacion())
                .puntajePromedio(e.getPuntajePromedio())
                .comentario(e.getComentario())
                .recomendaria(e.getRecomendaria())
                .creadoEn(e.getCreadoEn())
                .build();
    }
}
