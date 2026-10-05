package com.edutrack.modules.convenio.dto;
// DTO de entrada para crear/editar convenio: solo los campos que el cliente puede fijar
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.time.LocalDate;

@Data
public class ConvenioRequestDTO {
    @NotNull  private Long empresaId;
    @NotBlank private String descripcion;
    @NotNull  private LocalDate fechaInicio;
    @NotNull  private LocalDate fechaFin;
}
