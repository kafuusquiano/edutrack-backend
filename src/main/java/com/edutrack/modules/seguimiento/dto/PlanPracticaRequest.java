package com.edutrack.modules.seguimiento.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class PlanPracticaRequest {
    @NotBlank @Size(max = 5000)
    private String objetivos;

    @NotBlank @Size(max = 5000)
    private String actividades;

    @Size(max = 500)
    private String horario;
}
