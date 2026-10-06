package com.edutrack.modules.auth.dto;
// DTO de entrada para activar una cuenta invitada (código recibido por correo + contraseña elegida)
import jakarta.validation.constraints.Email;
import com.edutrack.security.PasswordSegura;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ActivarInvitacionRequest {
    @NotBlank @Email private String email;
    @NotBlank private String codigo;
    @NotBlank @PasswordSegura
    private String password;
}
