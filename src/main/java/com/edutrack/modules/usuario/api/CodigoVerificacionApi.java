package com.edutrack.modules.usuario.api;

import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.repository.CodigoVerificacionRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado CodigoVerificacion para los demás módulos (auth, privacidad, security).
 * Otros módulos no usan CodigoVerificacionRepository directamente: así el módulo usuario controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class CodigoVerificacionApi {

    private final CodigoVerificacionRepository repositorio;

    public void deleteAll(Iterable<? extends CodigoVerificacion> entidades) {
        repositorio.deleteAll(entidades);
    }

    public List<CodigoVerificacion> findByEmail(String email) {
        return repositorio.findByEmail(email);
    }

    public Optional<CodigoVerificacion> findById(Long id) {
        return repositorio.findById(id);
    }

    public Optional<CodigoVerificacion> findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(String email, String tipo) {
        return repositorio.findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(email, tipo);
    }

    public void invalidarCodigos(String email, String tipo) {
        repositorio.invalidarCodigos(email, tipo);
    }

    public CodigoVerificacion save(CodigoVerificacion entidad) {
        return repositorio.save(entidad);
    }
}
