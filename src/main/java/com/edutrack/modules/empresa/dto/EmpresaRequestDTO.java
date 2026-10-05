package com.edutrack.modules.empresa.dto;
// DTO de entrada para crear/editar empresa: sin activa, usuario ni institución
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class EmpresaRequestDTO {
    private String nombre;
    @Size(max = 11) private String ruc;
    private String sector;
    private String direccion;
    private String telefono;
    private String contactoNombre;
    @Email private String contactoEmail;
}
