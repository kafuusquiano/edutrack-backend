package com.edutrack.modules.notificacion.entity;

import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.shared.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "notificaciones")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Notificacion extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    private String titulo;

    @Column(nullable = false)
    private String mensaje;

    private String tipo;

    // Ruta del frontend a la que lleva la notificación (aviso, conversación); null si no lleva a ningún lado
    private String enlace;

    @Builder.Default
    private Boolean leida = false;

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}