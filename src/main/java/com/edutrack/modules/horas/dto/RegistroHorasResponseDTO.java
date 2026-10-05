package com.edutrack.modules.horas.dto;
// DTO de registro de horas (respuesta): sin la solicitud anidada (también es lo que EduBot envía a Gemini)
import com.edutrack.modules.horas.entity.RegistroHoras;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class RegistroHorasResponseDTO {
    private Long id;
    private Long solicitudId;
    private LocalDate fecha;
    private Integer horas;
    private String descripcion;
    private LocalDateTime creadoEn;

    public static RegistroHorasResponseDTO de(RegistroHoras r) {
        return RegistroHorasResponseDTO.builder()
                .id(r.getId())
                .solicitudId(r.getSolicitud() != null ? r.getSolicitud().getId() : null)
                .fecha(r.getFecha())
                .horas(r.getHoras())
                .descripcion(r.getDescripcion())
                .creadoEn(r.getCreadoEn())
                .build();
    }
}
