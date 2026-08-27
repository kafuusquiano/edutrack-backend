package com.edutrack.modules.usuario.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class UsuarioRequestDTO {
    @NotBlank(message = "El nombre es obligatorio")
    private String nombre;
    private String carrera;
    private String ciclo;
    private String ruc;
    private String sector;
}