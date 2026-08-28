// src/main/java/com/edutrack/modules/auth/dto/RecuperarPasswordRequest.java
package com.edutrack.modules.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class RecuperarPasswordRequest {
    @NotBlank @Email
    private String email;
}