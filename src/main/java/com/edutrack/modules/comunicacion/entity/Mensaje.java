package com.edutrack.modules.comunicacion.entity;

import com.edutrack.shared.tenant.TenantEntity;
import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.entity.TipoDocumento;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDateTime;

@Entity
@Table(name = "mensajes")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Mensaje extends TenantEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "conversacion_id", nullable = false)
    private Conversacion conversacion;

    // null en los mensajes de SISTEMA
    @ManyToOne
    @JoinColumn(name = "autor_id")
    private Usuario autor;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 25)
    private TipoMensaje tipo;

    @Column(columnDefinition = "text")
    private String texto;

    // SOLICITUD_DOCUMENTO: qué documento se pide y, cuando se entrega, cuál fue
    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(length = 30)
    private TipoDocumento tipoDocumento;

    @ManyToOne
    @JoinColumn(name = "documento_id")
    private Documento documento;

    private LocalDateTime editadoEn;

    private LocalDateTime eliminadoEn;

    @Column(nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}
