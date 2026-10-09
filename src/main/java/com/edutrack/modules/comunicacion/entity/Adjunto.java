package com.edutrack.modules.comunicacion.entity;

import com.edutrack.shared.tenant.TenantEntity;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

// Archivo privado (Cloudinary) de un aviso o de un mensaje: nunca se expone su URL
@Entity
@Table(name = "adjuntos")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Adjunto extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "aviso_id")
    private Aviso aviso;

    @ManyToOne
    @JoinColumn(name = "mensaje_id")
    private Mensaje mensaje;

    @ManyToOne
    @JoinColumn(name = "subido_por", nullable = false)
    private Usuario subidoPor;

    @Column(nullable = false)
    private String nombre;

    @Column(nullable = false)
    private String publicId;

    @Column(nullable = false, length = 10)
    private String formato;

    @Column(nullable = false)
    private Long tamanoBytes;

    @Column(nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}
