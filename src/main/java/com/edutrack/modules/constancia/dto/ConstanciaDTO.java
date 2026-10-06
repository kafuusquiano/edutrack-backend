package com.edutrack.modules.constancia.dto;
// Datos de una constancia. La versión pública (verificación) no lleva ids internos.
import com.edutrack.modules.constancia.entity.Constancia;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConstanciaDTO {
    private Long id;
    private Long solicitudId;
    private String codigo;
    private String estudianteNombre;
    private String estudianteCarrera;
    private String institucionNombre;
    private String empresaNombre;
    private String supervisorNombre;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private Integer horasAprobadas;
    private BigDecimal promedioEvaluacion;
    private LocalDateTime emitidaEn;
    private boolean valida;
    private LocalDateTime anuladaEn;
    private String motivoAnulacion;
    private String urlVerificacion;

    public static ConstanciaDTO de(Constancia c, String urlVerificacion) {
        return ConstanciaDTO.builder()
                .id(c.getId())
                .solicitudId(c.getSolicitud().getId())
                .codigo(c.getCodigo())
                .estudianteNombre(c.getEstudianteNombre())
                .estudianteCarrera(c.getEstudianteCarrera())
                .institucionNombre(c.getInstitucionNombre())
                .empresaNombre(c.getEmpresaNombre())
                .supervisorNombre(c.getSupervisorNombre())
                .fechaInicio(c.getFechaInicio())
                .fechaFin(c.getFechaFin())
                .horasAprobadas(c.getHorasAprobadas())
                .promedioEvaluacion(c.getPromedioEvaluacion())
                .emitidaEn(c.getEmitidaEn())
                .valida(!c.isAnulada())
                .anuladaEn(c.getAnuladaEn())
                .motivoAnulacion(c.getMotivoAnulacion())
                .urlVerificacion(urlVerificacion)
                .build();
    }

    /** Lo mínimo para comprobar la autenticidad: sin ids, sin carrera ni evaluación. */
    public static ConstanciaDTO publica(Constancia c) {
        return ConstanciaDTO.builder()
                .codigo(c.getCodigo())
                .estudianteNombre(c.getEstudianteNombre())
                .institucionNombre(c.getInstitucionNombre())
                .empresaNombre(c.getEmpresaNombre())
                .fechaInicio(c.getFechaInicio())
                .fechaFin(c.getFechaFin())
                .horasAprobadas(c.getHorasAprobadas())
                .emitidaEn(c.getEmitidaEn())
                .valida(!c.isAnulada())
                .anuladaEn(c.getAnuladaEn())
                .build();
    }
}
