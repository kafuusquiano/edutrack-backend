package com.edutrack.modules.horas.dto;
// DTO de registro de horas (respuesta): sin la solicitud anidada (también es lo que EduBot envía a Gemini)
import com.edutrack.modules.horas.entity.EstadoHoras;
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
    private EstadoHoras estado;
    private String revisadoPor;
    private LocalDateTime revisadoEn;
    private String comentarioRevision;
    private LocalDateTime creadoEn;

    // Para la bandeja de revisión de la empresa o el supervisor
    private String estudianteNombre;

    public static RegistroHorasResponseDTO de(RegistroHoras r) {
        return RegistroHorasResponseDTO.builder()
                .id(r.getId())
                .solicitudId(r.getSolicitud() != null ? r.getSolicitud().getId() : null)
                .fecha(r.getFecha())
                .horas(r.getHoras())
                .descripcion(r.getDescripcion())
                .estado(r.getEstado())
                .revisadoPor(r.getRevisadoPor() != null ? r.getRevisadoPor().getNombre() : null)
                .revisadoEn(r.getRevisadoEn())
                .comentarioRevision(r.getComentarioRevision())
                .creadoEn(r.getCreadoEn())
                .build();
    }

    public static RegistroHorasResponseDTO conEstudiante(RegistroHoras r) {
        RegistroHorasResponseDTO dto = de(r);
        dto.setEstudianteNombre(r.getSolicitud().getEstudiante().getNombre());
        return dto;
    }
}
