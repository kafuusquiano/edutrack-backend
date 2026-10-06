package com.edutrack.modules.plataforma.dto;
// Institución vista desde el panel de plataforma: datos, administradores y uso (solo cifras, sin datos personales)
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

@Data
@Builder
public class InstitucionPlataformaDTO {
    private Long id;
    private String nombre;
    private String codigo;
    private Integer horasRequeridas;
    private Boolean activa;
    private String contactoEmail;
    private LocalDateTime creadoEn;
    private LocalDateTime ultimaActividad;

    /** Cuentas activas por rol. */
    private Map<String, Long> usuariosPorRol;
    /** Prácticas por estado. */
    private Map<String, Long> practicasPorEstado;
    private List<Administrador> administradores;

    public record Administrador(Long id, String nombre, String email, boolean pendiente) {}
}
