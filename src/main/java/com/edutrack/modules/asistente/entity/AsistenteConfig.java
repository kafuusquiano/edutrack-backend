package com.edutrack.modules.asistente.entity;

import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.shared.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "asistente_config")
// Igualdad por los campos propios (no los heredados de TenantEntity), como ya hacía Lombok por defecto
@Data
@EqualsAndHashCode(callSuper = false)
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AsistenteConfig extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne
    @JoinColumn(name = "usuario_id", nullable = false, unique = true)
    private Usuario usuario;

    @Builder.Default private Boolean puedeVerSolicitudes  = true;
    @Builder.Default private Boolean puedeVerHoras        = true;
    @Builder.Default private Boolean puedeVerDocumentos   = true;
    @Builder.Default private Boolean puedeVerUsuarios     = false;
    @Builder.Default private Boolean puedeCrearRegistros  = false;
    @Builder.Default private Boolean puedeCambiarEstados  = false;
    @Builder.Default private Boolean puedeEliminar        = false;
}