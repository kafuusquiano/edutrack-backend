package com.edutrack.modules.solicitud.dto;
// DTO de entrada: supervisor asignado a una práctica (null = quitar asignación)
import lombok.Data;

@Data
public class AsignarSupervisorDTO {
    private Long supervisorId;
}
