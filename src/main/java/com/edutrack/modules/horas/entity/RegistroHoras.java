package com.edutrack.modules.horas.entity;
// Entidad RegistroHoras (fecha, horas, descripción, solicitud)
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.common.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "registro_horas")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class RegistroHoras extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "solicitud_id", nullable = false)
    private Solicitud solicitud;

    @Column(nullable = false)
    private LocalDate fecha;

    @Column(nullable = false)
    private Integer horas;

    private String descripcion;

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}