package com.edutrack.modules.curriculum.dto;
// Estudiante visible en el directorio de talento (solo datos que decidió mostrar)
import com.edutrack.modules.curriculum.entity.Curriculum;
import com.edutrack.modules.usuario.entity.Usuario;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class TalentoDTO {
    private Long estudianteId;
    private String nombre;
    private String carrera;
    private String ciclo;
    private String fotoPerfil;
    private LocalDateTime cvActualizado;

    public static TalentoDTO de(Curriculum c) {
        Usuario u = c.getUsuario();
        return TalentoDTO.builder()
                .estudianteId(u.getId())
                .nombre(u.getNombre())
                .carrera(u.getCarrera())
                .ciclo(u.getCiclo())
                .fotoPerfil(u.getFotoPerfil())
                .cvActualizado(c.getSubidoEn())
                .build();
    }
}
