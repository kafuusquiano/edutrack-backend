package com.edutrack.modules.comunicacion.dto;
// Qué puede elegir quien redacta un aviso: alcances permitidos, estudiantes y carreras
import com.edutrack.modules.comunicacion.entity.AlcanceAviso;
import com.edutrack.modules.usuario.entity.Usuario;

import java.util.List;

public record OpcionesAvisoDTO(List<AlcanceAviso> alcances, List<Estudiante> estudiantes, List<String> carreras) {

    public record Estudiante(Long id, String nombre, String carrera, String fotoPerfil) {
        public static Estudiante de(Usuario u) {
            return new Estudiante(u.getId(), u.getNombre(), u.getCarrera(), u.getFotoPerfil());
        }
    }
}
