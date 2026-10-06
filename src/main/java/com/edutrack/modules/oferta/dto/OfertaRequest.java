package com.edutrack.modules.oferta.dto;

import com.edutrack.modules.oferta.entity.OfertaPractica;
import jakarta.validation.constraints.*;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class OfertaRequest {
    @NotBlank @Size(max = 150)
    private String titulo;

    @NotBlank @Size(max = 5000)
    private String descripcion;

    @Size(max = 3000)
    private String requisitos;

    @Size(max = 100)
    private String area;

    @NotNull
    private OfertaPractica.Modalidad modalidad;

    @NotNull @Min(1) @Max(100)
    private Integer vacantes;

    /** Vacío = todas las carreras. */
    @Size(max = 20)
    private List<@Size(max = 100) String> carreras;

    @NotNull
    private LocalDate fechaInicio;

    @NotNull
    private LocalDate fechaFin;

    @NotNull
    private LocalDate cierrePostulacion;
}
