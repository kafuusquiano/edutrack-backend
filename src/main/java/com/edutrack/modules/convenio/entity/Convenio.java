package com.edutrack.modules.convenio.entity;

import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.shared.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "convenios")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Convenio extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @Column(nullable = false)
    private String descripcion;

    @Column(nullable = false)
    private LocalDate fechaInicio;

    @Column(nullable = false)
    private LocalDate fechaFin;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private EstadoConvenio estado = EstadoConvenio.VIGENTE;

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activo = true;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}