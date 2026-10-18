package com.edutrack.modules.documento.entity;
// Entidad Documento (url, tipo, solicitud)
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.shared.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

@Entity
@Table(name = "documentos")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Documento extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "solicitud_id", nullable = false)
    private Solicitud solicitud;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TipoDocumento tipo;

    @Column(nullable = false)
    private String nombre;

    // Solo documentos antiguos (públicos); los privados no tienen URL y se sirven desde el backend
    private String url;

    private String publicId; // ID de Cloudinary para descargar y eliminar

    private String formato;      // pdf, jpg, png

    private String recursoTipo;  // documentos antiguos: "image" o "raw" (necesario para borrarlos)

    @Column(nullable = false)
    @Builder.Default
    private Boolean privado = false;

    @Column(updatable = false)
    private LocalDateTime fechaSubida;

    @PrePersist
    protected void onCreate() {
        fechaSubida = LocalDateTime.now();
    }
}