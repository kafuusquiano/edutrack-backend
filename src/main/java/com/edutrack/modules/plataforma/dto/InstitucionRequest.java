package com.edutrack.modules.plataforma.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class InstitucionRequest {
    @NotBlank @Size(max = 150)
    private String nombre;

    /** Código que la institución entrega a sus usuarios para registrarse (ej. UPC2026). Solo al crear. */
    @Pattern(regexp = "^[A-Za-z0-9-]{3,30}$", message = "debe tener de 3 a 30 letras, números o guiones")
    private String codigo;

    @NotNull @Min(1) @Max(2000)
    private Integer horasRequeridas;

    @Email @Size(max = 255)
    private String contactoEmail;

    // Primer administrador (solo al crear): recibe la invitación por correo
    @Size(max = 150)
    private String adminNombre;

    @Email @Size(max = 255)
    private String adminEmail;
}
