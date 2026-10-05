package com.edutrack.modules.admin.dto;
// DTO de entrada: el administrador invita a un coordinador u otro administrador
import com.edutrack.modules.usuario.entity.Rol;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class InvitarUsuarioDTO {
    @NotBlank private String nombre;
    @NotBlank @Email private String email;
    @NotNull private Rol rol;
}
