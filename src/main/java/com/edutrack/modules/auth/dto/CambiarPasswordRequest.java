package com.edutrack.modules.auth.dto;

import jakarta.validation.constraints.NotBlank;
import com.edutrack.security.PasswordSegura;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class CambiarPasswordRequest {

    @NotBlank(message = "El código es obligatorio")
    private String codigo;

    @NotBlank(message = "La nueva contraseña es obligatoria")
    @PasswordSegura
    private String nuevaPassword;

    @NotBlank(message = "Debes confirmar la contraseña")
    private String confirmarPassword;
}