package com.edutrack.modules.institucion.dto;
// DTO de entrada: datos de la institución que su administrador puede cambiar
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class InstitucionRequestDTO {
    @NotBlank private String nombre;
    @NotNull @Min(1) @Max(2000) private Integer horasRequeridas;
}
