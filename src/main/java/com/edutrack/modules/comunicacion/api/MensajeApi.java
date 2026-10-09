package com.edutrack.modules.comunicacion.api;

import com.edutrack.modules.comunicacion.entity.Mensaje;
import com.edutrack.modules.comunicacion.entity.TipoMensaje;
import com.edutrack.modules.comunicacion.repository.MensajeRepository;
import com.edutrack.modules.documento.entity.TipoDocumento;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Mensaje para los demás módulos (privacidad).
 * Otros módulos no usan MensajeRepository directamente: así el módulo comunicacion controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class MensajeApi {

    private final MensajeRepository repositorio;

    public List<Mensaje> findByAutorIdOrderByIdAsc(Long autorId) {
        return repositorio.findByAutorIdOrderByIdAsc(autorId);
    }
}
