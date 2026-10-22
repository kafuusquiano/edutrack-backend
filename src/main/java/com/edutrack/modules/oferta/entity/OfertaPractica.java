package com.edutrack.modules.oferta.entity;

import com.edutrack.shared.tenant.TenantEntity;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.usuario.entity.Usuario;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.LinkedHashSet;
import java.util.Set;

/** Vacante de prácticas que publica una empresa con convenio vigente; los estudiantes postulan desde ella. */
@Entity
@Table(name = "ofertas_practica")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Builder
public class OfertaPractica extends TenantEntity {

    public enum Modalidad { PRESENCIAL, REMOTA, HIBRIDA }

    public enum Estado { ABIERTA, CERRADA }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "empresa_id", nullable = false)
    private Empresa empresa;

    @ManyToOne
    @JoinColumn(name = "convenio_id", nullable = false)
    private Convenio convenio;

    @Column(nullable = false, length = 150)
    private String titulo;

    @Column(nullable = false, columnDefinition = "text")
    private String descripcion;

    @Column(columnDefinition = "text")
    private String requisitos;

    @Column(length = 100)
    private String area;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 15)
    private Modalidad modalidad;

    @Column(nullable = false)
    private Integer vacantes;

    /** Carreras a las que va dirigida (tabla oferta_carreras, V16). Vacía = todas. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "oferta_carreras", joinColumns = @JoinColumn(name = "oferta_id"))
    @Column(name = "carrera", nullable = false, length = 100)
    @OrderBy
    @Builder.Default
    private Set<String> carreras = new LinkedHashSet<>();

    @Column(nullable = false)
    private LocalDate fechaInicio;

    @Column(nullable = false)
    private LocalDate fechaFin;

    @Column(nullable = false)
    private LocalDate cierrePostulacion;

    @Enumerated(EnumType.STRING)
    @JdbcTypeCode(SqlTypes.VARCHAR)
    @Column(nullable = false, length = 15)
    @Builder.Default
    private Estado estado = Estado.ABIERTA;

    @ManyToOne
    @JoinColumn(name = "creado_por", nullable = false)
    private Usuario creadoPor;

    @Column(nullable = false, updatable = false)
    private LocalDateTime creadoEn;

    @PrePersist
    protected void onCreate() {
        creadoEn = LocalDateTime.now();
    }

    /** Sin carreras = abierta a todas; si no, compara sin distinguir mayúsculas. */
    public boolean dirigidaA(String carrera) {
        if (carreras.isEmpty()) return true;
        return carrera != null && carreras.stream().anyMatch(c -> c.equalsIgnoreCase(carrera));
    }

    /** Abierta y dentro del plazo de postulación. */
    public boolean admitePostulaciones() {
        return estado == Estado.ABIERTA && !LocalDate.now().isAfter(cierrePostulacion);
    }
}
