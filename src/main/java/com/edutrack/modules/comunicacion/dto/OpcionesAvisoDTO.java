package com.edutrack.modules.comunicacion.dto;
// Qué puede elegir quien redacta un aviso: alcances permitidos, personas (estudiantes, empresas, supervisores) y carreras
import com.edutrack.modules.comunicacion.entity.AlcanceAviso;
import com.edutrack.modules.usuario.entity.Usuario;

import java.util.List;

public record OpcionesAvisoDTO(List<AlcanceAviso> alcances, List<Persona> personas, List<String> carreras) {

    public record Persona(Long id, String nombre, String rol, String carrera, String empresa, String fotoPerfil) {
        public static Persona de(Usuario u) {
            return new Persona(u.getId(), u.getNombre(), u.getRol() != null ? u.getRol().name() : null, u.getCarrera(),
                    u.getEmpresa() != null ? u.getEmpresa().getNombre() : null, u.getFotoPerfil());
        }
    }
}
