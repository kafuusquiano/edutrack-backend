package com.edutrack.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class VerificarEmailRequest {
    @NotBlank @Email
    private String email;
    @NotBlank
    private String codigo;
}