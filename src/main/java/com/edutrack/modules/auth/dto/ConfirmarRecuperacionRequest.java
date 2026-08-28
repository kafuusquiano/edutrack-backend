// src/main/java/com/edutrack/modules/auth/dto/ConfirmarRecuperacionRequest.java
package com.edutrack.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ConfirmarRecuperacionRequest {
    @NotBlank @Email
    private String email;

    @NotBlank
    private String codigo;

    @NotBlank @Size(min = 6, message = "Mínimo 6 caracteres")
    private String nuevaPassword;

    @NotBlank
    private String confirmarPassword;
}