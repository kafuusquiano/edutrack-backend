package com.edutrack.modules.empresa.entity;

import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.common.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "empresas", uniqueConstraints =
        @UniqueConstraint(name = "uk_empresas_institucion_ruc", columnNames = {"institucion_id", "ruc"}))
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Empresa extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    private String ruc;

    private String sector;
    private String direccion;
    private String telefono;
    private String contactoNombre;
    private String contactoEmail;

    @OneToOne
    @JoinColumn(name = "usuario_id")
    private Usuario usuario;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activa = true;

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}