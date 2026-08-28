package com.edutrack.modules.usuario.dto;

import com.edutrack.modules.usuario.entity.Rol;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UsuarioDTO {
    private Long          id;
    private String        nombre;
    private String        email;
    private Rol           rol;
    private String        carrera;
    private String        ciclo;
    private String        ruc;
    private String        sector;
    private String        fotoPerfil; 
    private Boolean       activo;
    private LocalDateTime creadoEn;
    
}