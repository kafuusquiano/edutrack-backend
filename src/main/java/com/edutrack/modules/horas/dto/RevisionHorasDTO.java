package com.edutrack.modules.horas.dto;
// Aprobar o rechazar uno o varios registros de horas
import com.edutrack.modules.horas.entity.EstadoHoras;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.util.List;

@Data
public class RevisionHorasDTO {
    @NotEmpty @Size(max = 200)
    private List<Long> ids;

    @NotNull
    private EstadoHoras estado;          // APROBADO o RECHAZADO

    @Size(max = 500)
    private String comentario;           // obligatorio al rechazar
}
