package com.edutrack.modules.contacto.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

// Mensaje del formulario de contacto público (no pertenece a ninguna institución)
@Entity
@Table(name = "mensajes_contacto")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class MensajeContacto {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false, length = 150)
    private String email;

    @Column(nullable = false, length = 60)
    private String asunto;

    @Column(nullable = false, columnDefinition = "text")
    private String mensaje;

    private String ip;

    // Momento en que aceptó la política de privacidad (Ley 29733)
    @Column(nullable = false)
    private LocalDateTime aceptoPrivacidadEn;

    @Column(nullable = false)
    @Builder.Default
    private Boolean atendido = false;

    @Column(nullable = false)
    private LocalDateTime creadoEn;
}
