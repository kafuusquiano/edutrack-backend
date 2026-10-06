package com.edutrack.modules.comunicacion.entity;

import com.edutrack.common.tenant.TenantEntity;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

// Un estudiante que recibió un aviso: permite saber quién lo leyó y quién completó lo pedido
@Entity
@Table(name = "aviso_destinatarios")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class AvisoDestinatario extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "aviso_id", nullable = false)
    private Aviso aviso;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    private LocalDateTime leidoEn;

    private LocalDateTime completadoEn;
}
