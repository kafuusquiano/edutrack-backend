package com.edutrack.modules.seguimiento.dto;
// Revisión de un plan (aprobar u observar) o de un informe semanal (comentario del supervisor)
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class RevisionRequest {
    /** Plan: true = aprobar, false = observar (con comentario obligatorio). Informe: se ignora. */
    private boolean aprobar = true;

    @Size(max = 1000)
    private String comentario;
}
