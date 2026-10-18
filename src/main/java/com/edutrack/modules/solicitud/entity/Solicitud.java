package com.edutrack.modules.solicitud.entity;

import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.oferta.entity.OfertaPractica;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.shared.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "solicitudes")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Solicitud extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "estudiante_id", nullable = false)
    private Usuario estudiante;

    @ManyToOne
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @ManyToOne
    @JoinColumn(name = "convenio_id")
    private Convenio convenio;

    // Oferta desde la que se postuló (opcional)
    @ManyToOne
    @JoinColumn(name = "oferta_id")
    private OfertaPractica oferta;

    // Supervisor de la empresa asignado a la práctica (opcional)
    @ManyToOne
    @JoinColumn(name = "supervisor_id")
    private Usuario supervisor;

    @Column(nullable = false)
    private LocalDate fechaInicio;

    @Column(nullable = false)
    private LocalDate fechaFin;

    private String descripcion;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private EstadoSolicitud estado = EstadoSolicitud.PENDIENTE;

    @Builder.Default
    private Boolean evaluada = false;

    // Por qué se rechazó o canceló (se le comunica al estudiante)
    @Column(length = 500)
    private String motivoEstado;

    // Quién finalizó la práctica (empresa o supervisor) y cuándo
    private LocalDateTime finalizadaEn;

    @ManyToOne
    @JoinColumn(name = "finalizada_por_id")
    private Usuario finalizadaPor;

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}