package com.edutrack.modules.comunicacion.api;

import com.edutrack.modules.comunicacion.entity.Aviso;
import com.edutrack.modules.comunicacion.repository.AvisoRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Aviso para los demás módulos (calendario, privacidad).
 * Otros módulos no usan AvisoRepository directamente: así el módulo comunicacion controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class AvisoApi {

    private final AvisoRepository repositorio;

    public List<Aviso> findByAutorIdOrderByCreadoEnDesc(Long autorId) {
        return repositorio.findByAutorIdOrderByCreadoEnDesc(autorId);
    }
}
