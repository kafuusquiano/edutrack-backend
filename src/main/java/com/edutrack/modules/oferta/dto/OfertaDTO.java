package com.edutrack.modules.oferta.dto;

import com.edutrack.modules.oferta.entity.OfertaPractica;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Arrays;
import java.util.List;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class OfertaDTO {
    private Long id;
    private Long empresaId;
    private String empresaNombre;
    private String empresaSector;
    private String titulo;
    private String descripcion;
    private String requisitos;
    private String area;
    private OfertaPractica.Modalidad modalidad;
    private Integer vacantes;
    private List<String> carreras;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private LocalDate cierrePostulacion;
    private OfertaPractica.Estado estado;
    private boolean admitePostulaciones;
    private LocalDateTime creadoEn;

    // Para la empresa y la coordinación
    private Long postulantes;
    // Para el estudiante
    private Boolean yaPostule;

    public static OfertaDTO de(OfertaPractica o) {
        return OfertaDTO.builder()
                .id(o.getId())
                .empresaId(o.getEmpresa().getId())
                .empresaNombre(o.getEmpresa().getNombre())
                .empresaSector(o.getEmpresa().getSector())
                .titulo(o.getTitulo())
                .descripcion(o.getDescripcion())
                .requisitos(o.getRequisitos())
                .area(o.getArea())
                .modalidad(o.getModalidad())
                .vacantes(o.getVacantes())
                .carreras(o.getCarreras() == null ? List.of() : Arrays.asList(o.getCarreras().split("\\|")))
                .fechaInicio(o.getFechaInicio())
                .fechaFin(o.getFechaFin())
                .cierrePostulacion(o.getCierrePostulacion())
                .estado(o.getEstado())
                .admitePostulaciones(o.admitePostulaciones())
                .creadoEn(o.getCreadoEn())
                .build();
    }
}
