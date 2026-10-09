package com.edutrack.modules.curriculum.api;

import com.edutrack.modules.curriculum.entity.Curriculum;
import com.edutrack.modules.curriculum.repository.CurriculumRepository;
import java.util.List;
import java.util.Optional;
import com.edutrack.modules.solicitud.spi.ConsultaCurriculum;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Curriculum para los demás módulos (privacidad, solicitud).
 * Otros módulos no usan CurriculumRepository directamente: así el módulo curriculum controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class CurriculumApi implements ConsultaCurriculum {

    private final CurriculumRepository repositorio;

    public void delete(Curriculum entidad) {
        repositorio.delete(entidad);
    }

    public boolean existsByUsuarioId(Long usuarioId) {
        return repositorio.existsByUsuarioId(usuarioId);
    }

    public Optional<Curriculum> findByUsuarioId(Long usuarioId) {
        return repositorio.findByUsuarioId(usuarioId);
    }
}
