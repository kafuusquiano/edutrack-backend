package com.edutrack.modules.empresa.dto;
// DTO de empresa (respuesta): sin el usuario asociado
import com.edutrack.modules.empresa.entity.Empresa;
import lombok.Builder;
import lombok.Data;

@Data
@Builder
public class EmpresaDTO {
    private Long id;
    private String nombre;
    private String ruc;
    private String sector;
    private String direccion;
    private String telefono;
    private String contactoNombre;
    private String contactoEmail;
    private Boolean activa;

    public static EmpresaDTO de(Empresa e) {
        return EmpresaDTO.builder()
                .id(e.getId())
                .nombre(e.getNombre())
                .ruc(e.getRuc())
                .sector(e.getSector())
                .direccion(e.getDireccion())
                .telefono(e.getTelefono())
                .contactoNombre(e.getContactoNombre())
                .contactoEmail(e.getContactoEmail())
                .activa(e.getActiva())
                .build();
    }
}
