package com.edutrack.modules.seguimiento.entity;

import com.edutrack.common.tenant.TenantEntity;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

/**
 * Plan de prácticas: lo redactan el estudiante y su empresa, y lo aprueba la coordinación.
 * BORRADOR → ENVIADO → APROBADO, u OBSERVADO (con observación) para corregir y volver a enviar.
 */
@Entity
@Table(name = "planes_practica")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class PlanPractica extends TenantEntity {

    public enum Estado { BORRADOR, ENVIADO, APROBADO, OBSERVADO }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "solicitud_id", nullable = false, unique = true)
    private Solicitud solicitud;

    @Column(nullable = false, columnDefinition = "text")
    private String objetivos;

    @Column(nullable = false, columnDefinition = "text")
    private String actividades;

    @Column(length = 500)
    private String horario;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 15)
    @Builder.Default
    private Estado estado = Estado.BORRADOR;

    @Column(length = 1000)
    private String observacion;

    @ManyToOne
    @JoinColumn(name = "actualizado_por")
    private Usuario actualizadoPor;

    @ManyToOne
    @JoinColumn(name = "revisado_por")
    private Usuario revisadoPor;

    private LocalDateTime revisadoEn;

    @Column(nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @Column(nullable = false)
    private LocalDateTime actualizadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
        actualizadoEn = creadoEn;
    }

    @PreUpdate
    protected void onUpdate() {
        actualizadoEn = LocalDateTime.now();
    }
}
