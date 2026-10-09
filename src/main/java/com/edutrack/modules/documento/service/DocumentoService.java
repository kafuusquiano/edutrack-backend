package com.edutrack.modules.documento.service;

import com.edutrack.shared.exception.BadRequestException;
import org.springframework.transaction.annotation.Transactional;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.shared.response.ArchivoDescargable;
import com.edutrack.shared.service.AlmacenamientoArchivos;
import com.edutrack.shared.service.AlmacenamientoArchivos.TipoArchivo;
import com.edutrack.modules.documento.dto.DocumentoDTO;
import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.entity.TipoDocumento;
import com.edutrack.modules.documento.repository.DocumentoRepository;
import com.edutrack.modules.solicitud.api.SolicitudApi;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Set;

// Cada operación es atómica: si un paso falla (p. ej. al emitir la constancia o notificar),
// no quedan cambios a medias en la base de datos
@Transactional
@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentoService {

    private static final long MAX_SIZE_BYTES = 10 * 1024 * 1024; // 10 MB
    private static final Set<TipoArchivo> FORMATOS = Set.of(TipoArchivo.PDF, TipoArchivo.JPG, TipoArchivo.PNG);

    private final DocumentoRepository    documentoRepository;
    private final SolicitudApi    solicitudApi;
    private final AlmacenamientoArchivos almacenamiento;
    private final ControlAcceso          controlAcceso;

    public List<DocumentoDTO> getBySolicitud(Long solicitudId) {
        controlAcceso.verificarLectura(solicitudApi.findById(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada")));
        return documentoRepository.findBySolicitudId(solicitudId).stream().map(DocumentoDTO::de).toList();
    }

    /** Sube el documento como privado (sin URL pública), solo PDF/JPG/PNG de hasta 10 MB. */
    public DocumentoDTO subirDocumento(MultipartFile archivo, Long solicitudId, String tipoStr) {
        var solicitud = solicitudApi.findById(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));
        controlAcceso.verificarEstudianteDe(solicitud);

        TipoDocumento tipo;
        try {
            tipo = TipoDocumento.valueOf(tipoStr);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Tipo de documento inválido: " + tipoStr);
        }

        // Carpeta por institución: los archivos de cada cliente quedan separados
        String publicId = "edutrack/inst-" + solicitud.getInstitucionId() + "/documentos/doc_"
                + solicitudId + "_" + System.currentTimeMillis();
        var guardado = almacenamiento.subirPrivado(archivo, publicId, FORMATOS, MAX_SIZE_BYTES);

        Documento doc = Documento.builder()
                .solicitud(solicitud)
                .tipo(tipo)
                .nombre(archivo.getOriginalFilename())
                .publicId(guardado.publicId())
                .formato(guardado.formato())
                .privado(true)
                .build();
        return DocumentoDTO.de(documentoRepository.save(doc));
    }

    /** Contenido del documento para quien puede ver la solicitud (estudiante, su empresa, coordinación). */
    public ArchivoDescargable descargar(Long id) {
        Documento doc = getDocumento(id);
        controlAcceso.verificarLectura(doc.getSolicitud());
        var contenido = Boolean.TRUE.equals(doc.getPrivado())
                ? almacenamiento.descargarPrivado(doc.getPublicId(), doc.getFormato())
                : almacenamiento.descargarPublico(doc.getUrl(), doc.getFormato());
        return new ArchivoDescargable(doc.getNombre(), contenido.bytes(), contenido.mime());
    }

    public void eliminarDocumento(Long id) {
        Documento doc = getDocumento(id);
        controlAcceso.verificarEstudianteDe(doc.getSolicitud());

        if (doc.getPublicId() != null && !doc.getPublicId().isBlank()) {
            if (Boolean.TRUE.equals(doc.getPrivado())) {
                almacenamiento.eliminarPrivado(doc.getPublicId());
            } else {
                // Documento antiguo: se borra con su tipo de recurso real (antes siempre se usaba "raw" y fallaba)
                almacenamiento.eliminarPublico(doc.getPublicId(),
                        doc.getRecursoTipo() != null ? doc.getRecursoTipo() : "image");
            }
        }
        documentoRepository.delete(doc);
        log.info("Documento {} eliminado", id);
    }

    private Documento getDocumento(Long id) {
        return documentoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado"));
    }
}
