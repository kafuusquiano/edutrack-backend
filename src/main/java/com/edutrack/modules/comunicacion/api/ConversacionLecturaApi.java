package com.edutrack.modules.comunicacion.api;

import com.edutrack.modules.comunicacion.entity.ConversacionLectura;
import com.edutrack.modules.comunicacion.repository.ConversacionLecturaRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado ConversacionLectura para los demás módulos (privacidad).
 * Otros módulos no usan ConversacionLecturaRepository directamente: así el módulo comunicacion controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class ConversacionLecturaApi {

    private final ConversacionLecturaRepository repositorio;

    public void deleteAll(Iterable<? extends ConversacionLectura> entidades) {
        repositorio.deleteAll(entidades);
    }

    public List<ConversacionLectura> findByUsuarioId(Long usuarioId) {
        return repositorio.findByUsuarioId(usuarioId);
    }
}
