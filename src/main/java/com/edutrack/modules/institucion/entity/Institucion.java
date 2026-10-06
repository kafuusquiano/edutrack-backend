package com.edutrack.modules.institucion.entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDateTime;

// Cliente de la plataforma (universidad / instituto). No pertenece a ningún tenant.
@Entity
@Table(name = "instituciones")
@Data
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class Institucion {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String nombre;

    // Código que la institución entrega a sus usuarios para registrarse (ej. DEMO, UPC2026)
    @Column(nullable = false, unique = true, length = 50)
    private String codigo;

    @Column(nullable = false)
    @Builder.Default
    private Integer horasRequeridas = 480;

    @Column(nullable = false)
    @Builder.Default
    private Boolean activa = true;

    // Institución interna que aloja las cuentas de la plataforma: no admite registros ni aparece en los listados
    @Column(nullable = false)
    @Builder.Default
    private Boolean esPlataforma = false;

    // Contacto comercial de la institución (lo gestiona la plataforma)
    private String contactoEmail;

    @Column(updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }
}
