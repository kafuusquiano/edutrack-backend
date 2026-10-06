package com.edutrack.modules.comunicacion.dto;
// Mensaje del chat. Es el mismo para todos los participantes: "es mío" lo decide el frontend con autorId
import com.edutrack.modules.comunicacion.entity.CanalConversacion;
import com.edutrack.modules.comunicacion.entity.Mensaje;
import com.edutrack.modules.comunicacion.entity.TipoMensaje;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
public class MensajeDTO {
    private Long id;
    private Long solicitudId;
    private CanalConversacion canal;
    private TipoMensaje tipo;
    private String texto;            // null si fue eliminado
    private Long autorId;
    private String autorNombre;
    private String autorRol;
    private String autorFoto;
    private LocalDateTime creadoEn;
    private LocalDateTime editadoEn;
    private boolean eliminado;
    private List<AdjuntoDTO> adjuntos;

    // SOLICITUD_DOCUMENTO
    private String tipoDocumento;
    private String tipoDocumentoEtiqueta;
    private Long documentoId;
    private String documentoNombre;

    public static MensajeDTO de(Mensaje m, List<AdjuntoDTO> adjuntos) {
        var conv = m.getConversacion();
        var autor = m.getAutor();
        boolean eliminado = m.getEliminadoEn() != null;
        return MensajeDTO.builder()
                .id(m.getId())
                .solicitudId(conv.getSolicitud().getId())
                .canal(conv.getCanal())
                .tipo(m.getTipo())
                .texto(eliminado ? null : m.getTexto())
                .autorId(autor != null ? autor.getId() : null)
                .autorNombre(autor != null ? autor.getNombre() : "EduTrack")
                .autorRol(autor != null && autor.getRol() != null ? autor.getRol().name() : null)
                .autorFoto(autor != null ? autor.getFotoPerfil() : null)
                .creadoEn(m.getCreadoEn())
                .editadoEn(m.getEditadoEn())
                .eliminado(eliminado)
                .adjuntos(eliminado ? List.of() : adjuntos)
                .tipoDocumento(m.getTipoDocumento() != null ? m.getTipoDocumento().name() : null)
                .tipoDocumentoEtiqueta(m.getTipoDocumento() != null ? m.getTipoDocumento().etiqueta : null)
                .documentoId(m.getDocumento() != null ? m.getDocumento().getId() : null)
                .documentoNombre(m.getDocumento() != null ? m.getDocumento().getNombre() : null)
                .build();
    }
}
