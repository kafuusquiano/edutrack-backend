package com.edutrack.modules.solicitud.dto;
// DTO de solicitud
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import lombok.Builder;
import lombok.Data;
import java.time.LocalDate;

@Data
@Builder
public class SolicitudDTO {
    private Long id;
    private EstadoSolicitud estado;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private String descripcion;
    private String motivoEstado;
    private Long ofertaId;
    private String ofertaTitulo;
    private Boolean evaluada;          // relativo a quien consulta (ver SolicitudService.toDTO)
    private Double puntajePromedio;    // de la evaluación propia de quien consulta
    private Boolean horasCompletas;    // en curso con las horas requeridas aprobadas: ya se puede finalizar
    private String finalizadaPor;      // nombre de quien la finalizó (empresa o supervisor)
    private java.time.LocalDateTime finalizadaEn;
    private EstudianteInfo estudiante;
    private EmpresaInfo empresa;
    private SupervisorInfo supervisor;

    @Data @Builder
    public static class EstudianteInfo {
        private Long id;
        private String nombre;
        private String email;
        private String carrera;
        private Boolean tieneCv;     // para mostrar "Ver CV" solo si existe
    }

    @Data @Builder
    public static class SupervisorInfo {
        private Long id;
        private String nombre;
    }

    @Data @Builder
    public static class EmpresaInfo {
        private Long id;
        private String nombre;
    }
}