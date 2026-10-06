package com.edutrack.modules.contacto.dto;
// DTO de entrada del formulario de contacto público
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class ContactoRequestDTO {
    @NotBlank @Size(max = 100)
    private String nombre;

    @NotBlank @Email @Size(max = 150)
    private String email;

    @NotBlank @Size(max = 60)
    private String asunto;

    @NotBlank @Size(min = 20, max = 2000, message = "debe tener entre 20 y 2000 caracteres")
    private String mensaje;

    @AssertTrue(message = "debes aceptar la política de privacidad")
    private boolean aceptaPrivacidad;

    // Campo trampa (honeypot): invisible para personas; si llega con contenido, lo envió un bot
    private String website;
}
