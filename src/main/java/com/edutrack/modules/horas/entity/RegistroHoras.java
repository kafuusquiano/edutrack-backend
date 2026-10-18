package com.edutrack.modules.horas.entity;
// Entidad RegistroHoras (fecha, horas, descripción, solicitud) con su revisión
import com.edutrack.shared.tenant.TenantEntity;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Entity
@Table(name = "registro_horas")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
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

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 15)
    @Builder.Default
    private EstadoHoras estado = EstadoHoras.PENDIENTE;

    @ManyToOne
    @JoinColumn(name = "revisado_por")
    private Usuario revisadoPor;

    private LocalDateTime revisadoEn;

    @Column(length = 500)
    private String comentarioRevision;

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}
