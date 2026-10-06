package com.edutrack.modules.comunicacion.dto;

import com.edutrack.modules.documento.entity.TipoDocumento;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

@Data
public class SolicitarDocumentoRequest {
    @NotNull
    private TipoDocumento tipoDocumento;

    // Indicaciones opcionales ("con la firma del jefe de área")
    @Size(max = 1000)
    private String nota;
}
