package com.edutrack.modules.seguimiento.entity;

import com.edutrack.shared.tenant.TenantEntity;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Bitácora: un informe por semana (de lunes a domingo) que el supervisor revisa y comenta. */
@Entity
@Table(name = "informes_semanales")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class InformeSemanal extends TenantEntity {

    public enum Estado { ENVIADO, REVISADO }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "solicitud_id", nullable = false)
    private Solicitud solicitud;

    /** Lunes de la semana del informe. */
    @Column(nullable = false)
    private LocalDate semanaInicio;

    @Column(nullable = false, columnDefinition = "text")
    private String actividades;

    @Column(columnDefinition = "text")
    private String aprendizajes;

    @Column(columnDefinition = "text")
    private String dificultades;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 15)
    @Builder.Default
    private Estado estado = Estado.ENVIADO;

    @Column(length = 1000)
    private String comentario;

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
