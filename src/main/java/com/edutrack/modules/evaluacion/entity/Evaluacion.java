package com.edutrack.modules.evaluacion.entity;
// Entidad Evaluacion (puntaje, comentario, tipo, solicitud)
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.shared.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "evaluaciones")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Evaluacion extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "solicitud_id", nullable = false)
    private Solicitud solicitud;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoEvaluacion tipo;

    // Criterios de evaluación (1-5)
    private Integer puntualidad;
    private Integer responsabilidad;
    private Integer trabajoEquipo;
    private Integer conocimientos;
    private Integer comunicacion;

    private String comentario;

    // Encuesta: ¿la recomendarías? de 0 a 10 (estudiante → empresa; empresa → practicantes de la institución)
    private Integer recomendaria;

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }

    public Double getPuntajePromedio() {
        return (puntualidad + responsabilidad + trabajoEquipo + conocimientos + comunicacion) / 5.0;
    }
}