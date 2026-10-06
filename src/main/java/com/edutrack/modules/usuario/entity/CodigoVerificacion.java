package com.edutrack.modules.usuario.entity;

import jakarta.persistence.*;
import lombok.*;
import java.time.LocalDateTime;

@Entity
@Table(name = "codigos_verificacion")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class CodigoVerificacion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String email;

    @Column(nullable = false, length = 6)
    private String codigo;

    @Column(nullable = false)
    private String tipo;

    @Column(nullable = false)
    private Boolean usado;

    @Column(nullable = false)
    private LocalDateTime expiraEn;

    // Fallos acumulados: al llegar al máximo el código queda invalidado (ver VerificadorCodigos)
    @Column(nullable = false)
    @Builder.Default
    private Integer intentos = 0;

    @Column(nullable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
        if (usado == null) usado = false;
    }
}