package com.edutrack.modules.auth.dto;
// DTO de entrada para invitar a una persona (supervisor o coordinador)
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class InvitacionRequestDTO {
    @NotBlank private String nombre;
    @NotBlank @Email private String email;
}
