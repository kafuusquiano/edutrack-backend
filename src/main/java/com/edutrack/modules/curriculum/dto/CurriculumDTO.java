package com.edutrack.modules.curriculum.dto;
// DTO del CV propio (sin publicId ni URL: el archivo se obtiene desde el backend)
import com.edutrack.modules.curriculum.entity.Curriculum;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class CurriculumDTO {
    private String nombreArchivo;
    private Long tamanoBytes;
    private LocalDateTime subidoEn;
    private Boolean visibleEmpresas;
    private LocalDateTime consentimientoEn;

    public static CurriculumDTO de(Curriculum c) {
        return CurriculumDTO.builder()
                .nombreArchivo(c.getNombreArchivo())
                .tamanoBytes(c.getTamanoBytes())
                .subidoEn(c.getSubidoEn())
                .visibleEmpresas(c.getVisibleEmpresas())
                .consentimientoEn(c.getConsentimientoEn())
                .build();
    }
}
