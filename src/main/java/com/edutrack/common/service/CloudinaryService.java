// src/main/java/com/edutrack/common/service/CloudinaryService.java
package com.edutrack.common.service;

import com.cloudinary.Cloudinary;
import com.cloudinary.utils.ObjectUtils;
import com.edutrack.common.exception.BadRequestException;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class CloudinaryService {

    private final Cloudinary cloudinary;

    private static final long MAX_SIZE_BYTES = 2 * 1024 * 1024; // 2 MB
    private static final java.util.List<String> TIPOS_PERMITIDOS =
            java.util.List.of("image/jpeg", "image/png", "image/webp");

    public String subirFotoPerfil(MultipartFile file, Long usuarioId) {
        // Validaciones
        if (file == null || file.isEmpty()) {
            throw new BadRequestException("El archivo está vacío");
        }
        if (file.getSize() > MAX_SIZE_BYTES) {
            throw new BadRequestException("La imagen no debe superar 2 MB");
        }
        if (!TIPOS_PERMITIDOS.contains(file.getContentType())) {
            throw new BadRequestException("Solo se permiten imágenes JPG, PNG o WEBP");
        }

        try {
            Map<?, ?> result = cloudinary.uploader().upload(
                file.getBytes(),
                ObjectUtils.asMap(
                    "public_id",    "edutrack/perfiles/usuario_" + usuarioId,
                    "overwrite",    true,
                    "resource_type","image",
                    "transformation", ObjectUtils.asMap(
                        "width",  300,
                        "height", 300,
                        "crop",   "fill",
                        "gravity","face"
                    )
                )
            );
            String url = (String) result.get("secure_url");
            log.info("Foto de perfil subida para usuario {}: {}", usuarioId, url);
            return url;
        } catch (IOException e) {
            log.error("Error subiendo foto a Cloudinary: {}", e.getMessage());
            throw new RuntimeException("No se pudo subir la imagen");
        }
    }

    public void eliminarFoto(Long usuarioId) {
        try {
            cloudinary.uploader().destroy(
                "edutrack/perfiles/usuario_" + usuarioId,
                ObjectUtils.emptyMap()
            );
            log.info("Foto eliminada de Cloudinary para usuario {}", usuarioId);
        } catch (IOException e) {
            log.warn("No se pudo eliminar foto de Cloudinary: {}", e.getMessage());
        }
    }
}