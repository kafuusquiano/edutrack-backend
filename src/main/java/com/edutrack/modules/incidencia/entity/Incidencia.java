package com.edutrack.modules.incidencia.entity;

import com.edutrack.shared.incidencias.TipoIncidencia;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

/**
 * Registro interno de una incidencia (tabla incidencias, V14). No pertenece a una institución por filtro
 * (@TenantId): la plataforma necesita verlas todas y algunas ocurren sin sesión (tareas, login con Google).
 */
@Entity
@Table(name = "incidencias")
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class Incidencia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Código para soporte: INC-20261009-7F3K */
    @Column(nullable = false, unique = true, length = 24)
    private String codigo;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 40)
    private TipoIncidencia tipo;

    /** NORMAL o CRITICA (un correo que falla 3 veces seguidas) */
    @Column(nullable = false, length = 10)
    private String severidad;

    private Long institucionId;
    private Long usuarioId;

    @Column(length = 200)
    private String operacion;

    /** Causa para agrupar repeticiones (incluye el usuario en las incidencias de usuario) */
    @Column(nullable = false)
    private String clave;

    @Column(length = 1000)
    private String detalle;

    @Column(nullable = false)
    private LocalDateTime ocurridoEn;

    /** Veces que se repitió dentro de la ventana (se suma en la primera de un grupo) */
    @Column(nullable = false)
    private int ocurrencias;

    /** Código de la incidencia que ya avisó de esta misma causa (si se agrupó) */
    @Column(length = 24)
    private String agrupadaEn;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private EstadoAviso correoEstado;

    private LocalDateTime correoEnviadoEn;
}
