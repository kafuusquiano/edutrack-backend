package com.edutrack.modules.usuario.service;
// Lógica de negocio de usuarios
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository usuarioRepository;

    public List<Usuario> getAll() {
        return usuarioRepository.findAll();
    }

    public List<Usuario> getByRol(Rol rol) {
        return usuarioRepository.findByRol(rol);
    }

    public Usuario getById(Long id) {
        return usuarioRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    public Usuario getByEmail(String email) {
        return usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
    }

    public Usuario update(Long id, Usuario datos) {
        Usuario u = getById(id);
        u.setNombre(datos.getNombre());
        u.setCarrera(datos.getCarrera());
        u.setCiclo(datos.getCiclo());
        u.setRuc(datos.getRuc());
        u.setSector(datos.getSector());
        return usuarioRepository.save(u);
    }
}