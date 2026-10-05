package com.edutrack.modules.documento.service;

import com.cloudinary.Cloudinary;
import com.edutrack.modules.documento.dto.DocumentoDTO;
import com.cloudinary.utils.ObjectUtils;
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.entity.TipoDocumento;
import com.edutrack.modules.documento.repository.DocumentoRepository;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class DocumentoService {

    private static final long MAX_SIZE_BYTES = 10 * 1024 * 1024; // 10 MB

    private final DocumentoRepository documentoRepository;
    private final SolicitudRepository solicitudRepository;
    private final Cloudinary          cloudinary;
    private final ControlAcceso       controlAcceso;

    public List<DocumentoDTO> getBySolicitud(Long solicitudId) {
        controlAcceso.verificarLectura(solicitudRepository.findById(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada")));
        return documentoRepository.findBySolicitudId(solicitudId).stream().map(DocumentoDTO::de).toList();
    }

    public DocumentoDTO subirDocumento(MultipartFile archivo,
                                    Long solicitudId,
                                    String tipoStr) {
        if (archivo.isEmpty()) {
            throw new BadRequestException("El archivo no puede estar vacío");
        }
        if (archivo.getSize() > MAX_SIZE_BYTES) {
            throw new BadRequestException("El archivo no debe superar 10 MB");
        }

        var solicitud = solicitudRepository.findById(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));
        controlAcceso.verificarEstudianteDe(solicitud);

        TipoDocumento tipo;
        try {
            tipo = TipoDocumento.valueOf(tipoStr);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Tipo de documento inválido: " + tipoStr);
        }

        try {
            Map uploadResult = cloudinary.uploader().upload(
                    archivo.getBytes(),
                    ObjectUtils.asMap(
                            // Carpeta por institución: los archivos de cada cliente quedan separados
                            "folder",        "edutrack/inst-" + solicitud.getInstitucionId() + "/documentos",
                            "resource_type", "auto",
                            "type",          "upload",
                            "public_id",     "doc_" + solicitudId + "_" + System.currentTimeMillis()
                    )
            );

            String url      = (String) uploadResult.get("secure_url");
            String publicId = (String) uploadResult.get("public_id");

            Documento doc = Documento.builder()
                    .solicitud(solicitud)
                    .tipo(tipo)
                    .nombre(archivo.getOriginalFilename())
                    .url(url)
                    .publicId(publicId)
                    .build();

            return DocumentoDTO.de(documentoRepository.save(doc));

        } catch (IOException e) {
            log.error("Error al subir documento a Cloudinary: {}", e.getMessage());
            throw new BadRequestException("Error al subir el archivo");
        }
    }

    public void eliminarDocumento(Long id) {
        Documento doc = documentoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado"));
        controlAcceso.verificarEstudianteDe(doc.getSolicitud());

        if (doc.getPublicId() != null && !doc.getPublicId().isBlank()) {
            try {
                cloudinary.uploader().destroy(
                        doc.getPublicId(),
                        ObjectUtils.asMap("resource_type", "raw")
                );
                log.info("Documento eliminado de Cloudinary: {}", doc.getPublicId());
            } catch (Exception e) {
                log.warn("No se pudo eliminar de Cloudinary (se eliminará solo de BD): {}", e.getMessage());
            }
        }

        documentoRepository.delete(doc);
        log.info("Documento {} eliminado de BD", id);
    }
}