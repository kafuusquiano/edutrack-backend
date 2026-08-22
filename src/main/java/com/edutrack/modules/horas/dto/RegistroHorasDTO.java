package com.edutrack.modules.horas.dto;
// DTO de registro de horas
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import lombok.Data;
import java.time.LocalDate;

@Data
public class RegistroHorasDTO {
    @NotNull private Long solicitudId;
    @NotNull private LocalDate fecha;
    @NotNull @Min(1) private Integer horas;
    private String descripcion;
}