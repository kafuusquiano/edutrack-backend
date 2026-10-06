package com.edutrack.modules.comunicacion.entity;

import com.edutrack.common.tenant.TenantEntity;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

// Comunicado de coordinación, empresa o supervisor a uno o varios estudiantes
@Entity
@Table(name = "avisos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Aviso extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "autor_id", nullable = false)
    private Usuario autor;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(nullable = false, columnDefinition = "text")
    private String cuerpo;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 20)
    private AlcanceAviso alcance;

    // Texto para mostrar el alcance: nombre de la carrera, "3 estudiantes", etc.
    @Column(length = 150)
    private String alcanceDetalle;

    @Column(nullable = false)
    @Builder.Default
    private Boolean importante = false;

    // El estudiante debe hacer algo (subir un documento, asistir…) y marcarlo como hecho
    @Column(nullable = false)
    @Builder.Default
    private Boolean requiereAccion = false;

    private LocalDate fechaLimite;

    @Column(nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}
