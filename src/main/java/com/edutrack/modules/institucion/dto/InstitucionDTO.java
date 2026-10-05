package com.edutrack.modules.institucion.dto;
// DTO de institución (respuesta) para su configuración
import com.edutrack.modules.institucion.entity.Institucion;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class InstitucionDTO {
    private Long id;
    private String nombre;
    private String codigo;            // solo lectura: lo usan sus estudiantes y empresas para registrarse
    private Integer horasRequeridas;

    public static InstitucionDTO de(Institucion i) {
        return InstitucionDTO.builder()
                .id(i.getId())
                .nombre(i.getNombre())
                .codigo(i.getCodigo())
                .horasRequeridas(i.getHorasRequeridas())
                .build();
    }
}
