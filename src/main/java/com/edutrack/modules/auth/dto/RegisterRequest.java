package com.edutrack.modules.auth.dto;
// DTO de entrada para registro
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.security.PasswordSegura;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class RegisterRequest {
    @NotBlank
    private String nombre;
    @NotBlank @Email
    private String email;
    @NotBlank @PasswordSegura
    private String password;
    @NotNull
    private Rol rol;
    // Campos opcionales por rol
    private String carrera;
    private String ciclo;
    private String ruc;
    private String sector;
    // Opcional: si no se indica, se usa la institución por defecto
    private String codigoInstitucion;
}