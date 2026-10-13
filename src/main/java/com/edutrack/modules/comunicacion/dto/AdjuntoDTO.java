package com.edutrack.modules.comunicacion.dto;
// Adjunto de un aviso o mensaje: sin publicId ni URL (se descarga por /api/adjuntos/{id}/archivo)
import com.edutrack.shared.service.AlmacenamientoArchivos.TipoArchivo;
import com.edutrack.modules.comunicacion.entity.Adjunto;

public record AdjuntoDTO(Long id, String nombre, String formato, Long tamanoBytes, boolean esImagen, boolean esVideo) {

    public static AdjuntoDTO de(Adjunto a) {
        TipoArchivo tipo = TipoArchivo.deExtension(a.getFormato());
        return new AdjuntoDTO(a.getId(), a.getNombre(), a.getFormato(), a.getTamanoBytes(), tipo.esImagen(), tipo.esVideo());
    }
}
