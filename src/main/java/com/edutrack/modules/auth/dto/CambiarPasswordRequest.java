package com.edutrack.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CambiarPasswordRequest {

    @NotBlank(message = "El código es obligatorio")
    private String codigo;

    @NotBlank(message = "La nueva contraseña es obligatoria")
    @Size(min = 6, message = "Mínimo 6 caracteres")
    private String nuevaPassword;

    @NotBlank(message = "Debes confirmar la contraseña")
    private String confirmarPassword;
}