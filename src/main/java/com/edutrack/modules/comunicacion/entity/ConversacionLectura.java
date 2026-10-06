package com.edutrack.modules.comunicacion.entity;

import com.edutrack.common.tenant.TenantEntity;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;

// Hasta qué mensaje leyó cada participante (no leídos, "visto") y hasta cuál se le avisó por correo
@Entity
@Table(name = "conversacion_lecturas")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class ConversacionLectura extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "conversacion_id", nullable = false)
    private Conversacion conversacion;

    @ManyToOne
    @JoinColumn(name = "usuario_id", nullable = false)
    private Usuario usuario;

    @Column(nullable = false)
    @Builder.Default
    private Long ultimoLeidoId = 0L;

    @Column(nullable = false)
    @Builder.Default
    private Long correoHastaId = 0L;
}
