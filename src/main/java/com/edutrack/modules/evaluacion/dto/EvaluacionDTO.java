package com.edutrack.modules.evaluacion.dto;
// DTO de evaluación
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.util.Map;

@Data
public class EvaluacionDTO {
    @NotNull private Long solicitudId;
    @NotNull private TipoEvaluacion tipo;
    @NotNull private Map<String, Integer> puntajes;
    private String comentario;
    // Opcional: 0 a 10
    private Integer recomendaria;
}