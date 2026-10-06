// src/main/java/com/edutrack/modules/auth/dto/ConfirmarRecuperacionRequest.java
package com.edutrack.modules.auth.dto;

import jakarta.validation.constraints.Email;
import com.edutrack.security.PasswordSegura;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ConfirmarRecuperacionRequest {
    @NotBlank @Email
    private String email;

    @NotBlank
    private String codigo;

    @NotBlank @PasswordSegura
    private String nuevaPassword;

    @NotBlank
    private String confirmarPassword;
}