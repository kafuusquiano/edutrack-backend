package com.edutrack.modules.institucion.api;

import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.repository.InstitucionRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Institucion para los demás módulos (plataforma, security).
 * Otros módulos no usan InstitucionRepository directamente: así el módulo institucion controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class InstitucionApi {

    private final InstitucionRepository repositorio;

    public boolean existsByCodigoIgnoreCase(String codigo) {
        return repositorio.existsByCodigoIgnoreCase(codigo);
    }

    public List<Institucion> findByEsPlataformaFalseOrderByCreadoEnDesc() {
        return repositorio.findByEsPlataformaFalseOrderByCreadoEnDesc();
    }

    public Optional<Institucion> findById(Long id) {
        return repositorio.findById(id);
    }

    public Optional<Institucion> findFirstByEsPlataformaTrue() {
        return repositorio.findFirstByEsPlataformaTrue();
    }

    public Institucion save(Institucion entidad) {
        return repositorio.save(entidad);
    }
}
