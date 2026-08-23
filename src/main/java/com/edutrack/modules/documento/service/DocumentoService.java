package com.edutrack.modules.documento.service;
// Integración con Cloudinary para subida de PDFs e imágenes
import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.entity.TipoDocumento;
import com.edutrack.modules.documento.repository.DocumentoRepository;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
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

    private final DocumentoRepository documentoRepository;
    private final SolicitudRepository solicitudRepository;
    private final Cloudinary cloudinary;

    public List<Documento> getBySolicitud(Long solicitudId) {
        return documentoRepository.findBySolicitudId(solicitudId);
    }

    public Documento subirDocumento(MultipartFile archivo,
                                    Long solicitudId,
                                    String tipoStr) {
        if (archivo.isEmpty()) {
            throw new BadRequestException("El archivo no puede estar vacío");
        }

        var solicitud = solicitudRepository.findById(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));

        TipoDocumento tipo;
        try {
            tipo = TipoDocumento.valueOf(tipoStr);
        } catch (IllegalArgumentException e) {
            throw new BadRequestException("Tipo de documento inválido: " + tipoStr);
        }

        try {
            // Subir a Cloudinary
            Map uploadResult = cloudinary.uploader().upload(
                    archivo.getBytes(),
                    ObjectUtils.asMap(
                            "folder",          "edutrack/documentos",
                            "resource_type",   "auto",
                            "public_id",       "doc_" + solicitudId + "_" + System.currentTimeMillis()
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

            return documentoRepository.save(doc);

        } catch (IOException e) {
            log.error("Error al subir documento a Cloudinary: {}", e.getMessage());
            throw new BadRequestException("Error al subir el archivo");
        }
    }

    public void eliminarDocumento(Long id) {
        Documento doc = documentoRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Documento no encontrado"));
        try {
            cloudinary.uploader().destroy(
                    doc.getPublicId(),
                    ObjectUtils.asMap("resource_type", "auto")
            );
        } catch (IOException e) {
            log.warn("No se pudo eliminar de Cloudinary: {}", e.getMessage());
        }
        documentoRepository.delete(doc);
    }
}