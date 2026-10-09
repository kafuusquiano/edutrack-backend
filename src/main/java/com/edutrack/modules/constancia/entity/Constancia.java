package com.edutrack.modules.constancia.entity;

import com.edutrack.shared.tenant.TenantEntity;
import com.edutrack.modules.solicitud.entity.Solicitud;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * Constancia de prácticas. Los datos se copian al emitirla: el certificado no cambia aunque
 * después se modifiquen el nombre del estudiante, la empresa o los registros.
 */
@Entity
@Table(name = "constancias")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Constancia extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "solicitud_id", nullable = false, unique = true)
    private Solicitud solicitud;

    /** Código público de verificación (XXXX-XXXX-XXXX). */
    @Column(nullable = false, unique = true, length = 20)
    private String codigo;

    @Column(nullable = false)
    private String estudianteNombre;

    private String estudianteCarrera;

    @Column(nullable = false)
    private String institucionNombre;

    @Column(nullable = false)
    private String empresaNombre;

    private String supervisorNombre;

    @Column(nullable = false)
    private LocalDate fechaInicio;

    @Column(nullable = false)
    private LocalDate fechaFin;

    @Column(nullable = false)
    private Integer horasAprobadas;

    @Column(precision = 3, scale = 2)
    private BigDecimal promedioEvaluacion;

    @Column(nullable = false, updatable = false)
    private LocalDateTime emitidaEn;

    private LocalDateTime anuladaEn;

    @Column(length = 500)
    private String motivoAnulacion;

    @PrePersist
    protected void onCreate() {
        emitidaEn = LocalDateTime.now();
    }

    public boolean isAnulada() {
        return anuladaEn != null;
    }
}
