package com.edutrack.modules.auth.dto;

import com.edutrack.modules.usuario.entity.Rol;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class CompletarPerfilRequest {
    @NotNull(message = "El rol es obligatorio")
    private Rol    rol;
    private String carrera;
    private String ciclo;
    private String ruc;
    private String sector;
}