package com.edutrack.modules.documento.dto;
// DTO de documento (respuesta): sin la solicitud anidada ni el publicId de Cloudinary
import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.entity.TipoDocumento;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class DocumentoDTO {
    private Long id;
    private Long solicitudId;
    private TipoDocumento tipo;
    private String nombre;
    private String url;
    private LocalDateTime fechaSubida;

    public static DocumentoDTO de(Documento d) {
        return DocumentoDTO.builder()
                .id(d.getId())
                .solicitudId(d.getSolicitud() != null ? d.getSolicitud().getId() : null)
                .tipo(d.getTipo())
                .nombre(d.getNombre())
                .url(d.getUrl())
                .fechaSubida(d.getFechaSubida())
                .build();
    }
}
