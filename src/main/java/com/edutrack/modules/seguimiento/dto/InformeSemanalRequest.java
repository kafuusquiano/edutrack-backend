package com.edutrack.modules.seguimiento.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;

@Data
public class InformeSemanalRequest {
    /** Cualquier día de la semana: se guarda el lunes de esa semana. */
    @NotNull
    private LocalDate semana;

    @NotBlank @Size(max = 4000)
    private String actividades;

    @Size(max = 2000)
    private String aprendizajes;

    @Size(max = 2000)
    private String dificultades;
}
