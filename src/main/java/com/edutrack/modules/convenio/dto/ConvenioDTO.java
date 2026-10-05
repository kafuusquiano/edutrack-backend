package com.edutrack.modules.convenio.dto;
// DTO de convenio (respuesta): sin el usuario de la empresa ni datos internos
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDate;
import java.time.LocalDateTime;

@Data
@Builder
public class ConvenioDTO {
    private Long id;
    private String descripcion;
    private LocalDate fechaInicio;
    private LocalDate fechaFin;
    private EstadoConvenio estado;
    private Boolean activo;
    private LocalDateTime creadoEn;
    private EmpresaInfo empresa;

    @Data @Builder
    public static class EmpresaInfo {
        private Long id;
        private String nombre;
    }

    public static ConvenioDTO de(Convenio c) {
        return ConvenioDTO.builder()
                .id(c.getId())
                .descripcion(c.getDescripcion())
                .fechaInicio(c.getFechaInicio())
                .fechaFin(c.getFechaFin())
                .estado(c.getEstado())
                .activo(c.getActivo())
                .creadoEn(c.getCreadoEn())
                .empresa(c.getEmpresa() == null ? null : EmpresaInfo.builder()
                        .id(c.getEmpresa().getId())
                        .nombre(c.getEmpresa().getNombre())
                        .build())
                .build();
    }
}
