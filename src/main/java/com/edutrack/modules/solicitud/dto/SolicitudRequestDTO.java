package com.edutrack.modules.solicitud.dto;
// DTO de entrada para nueva solicitud
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDate;

@Data
public class SolicitudRequestDTO {
    @NotNull private Long convenioId;
    @NotNull private LocalDate fechaInicio;
    @NotNull private LocalDate fechaFin;
    private String descripcion;
}