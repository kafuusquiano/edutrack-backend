package com.edutrack.modules.comunicacion.dto;
// Aviso visto por quien lo recibe (con su estado de lectura) o por quien lo envió (con estadísticas)
import com.edutrack.modules.comunicacion.entity.AlcanceAviso;
import com.edutrack.modules.comunicacion.entity.Aviso;
import com.edutrack.modules.comunicacion.entity.AvisoDestinatario;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class AvisoDTO {
    private Long id;
    private String titulo;
    private String cuerpo;
    private String autorNombre;
    private String autorRol;
    private String autorEmpresa;
    private Boolean importante;
    private Boolean requiereAccion;
    private LocalDate fechaLimite;
    private LocalDateTime creadoEn;
    private List<AdjuntoDTO> adjuntos;

    // Para quien lo recibe
    private LocalDateTime leidoEn;
    private LocalDateTime completadoEn;

    // Para quien lo envió
    private AlcanceAviso alcance;
    private String alcanceDetalle;
    private Long totalDestinatarios;
    private Long leidos;
    private Long completados;

    private static AvisoDTOBuilder base(Aviso a, List<AdjuntoDTO> adjuntos) {
        return AvisoDTO.builder()
                .id(a.getId())
                .titulo(a.getTitulo())
                .cuerpo(a.getCuerpo())
                .autorNombre(a.getAutor().getNombre())
                .autorRol(a.getAutor().getRol() != null ? a.getAutor().getRol().name() : null)
                .autorEmpresa(a.getAutor().getEmpresa() != null ? a.getAutor().getEmpresa().getNombre() : null)
                .importante(a.getImportante())
                .requiereAccion(a.getRequiereAccion())
                .fechaLimite(a.getFechaLimite())
                .creadoEn(a.getCreadoEn())
                .adjuntos(adjuntos);
    }

    public static AvisoDTO recibido(AvisoDestinatario d, List<AdjuntoDTO> adjuntos) {
        return base(d.getAviso(), adjuntos)
                .leidoEn(d.getLeidoEn())
                .completadoEn(d.getCompletadoEn())
                .build();
    }

    public static AvisoDTO enviado(Aviso a, List<AdjuntoDTO> adjuntos, long total, long leidos, long completados) {
        return base(a, adjuntos)
                .alcance(a.getAlcance())
                .alcanceDetalle(a.getAlcanceDetalle())
                .totalDestinatarios(total)
                .leidos(leidos)
                .completados(completados)
                .build();
    }
}
