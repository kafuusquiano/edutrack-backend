package com.edutrack.modules.asistente.entity;

import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.common.tenant.TenantEntity;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "asistente_config")
@Data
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