package com.edutrack.modules.curriculum.entity;

import com.edutrack.shared.tenant.TenantEntity;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

// CV de un estudiante: archivo privado en Cloudinary, uno por estudiante
@Entity
@Table(name = "curriculums")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Curriculum extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    @Column(nullable = false)
    private String publicId;

    @Column(nullable = false)
    private String formato;

    @Column(nullable = false)
    private String nombreArchivo;

    @Column(nullable = false)
    private Long tamanoBytes;

    // El estudiante decide si las empresas de su institución lo encuentran en "Talento"
    @Column(nullable = false)
    @Builder.Default
    private Boolean visibleEmpresas = false;

    // Cuándo dio el consentimiento para mostrarlo (Ley 29733); null si no es visible
    private LocalDateTime consentimientoEn;

    @Column(nullable = false)
    private LocalDateTime subidoEn;
}
