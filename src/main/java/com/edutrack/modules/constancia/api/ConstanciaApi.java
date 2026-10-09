package com.edutrack.modules.constancia.api;

import com.edutrack.modules.constancia.entity.Constancia;
import com.edutrack.modules.constancia.repository.ConstanciaRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Constancia para los demás módulos (privacidad).
 * Otros módulos no usan ConstanciaRepository directamente: así el módulo constancia controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class ConstanciaApi {

    private final ConstanciaRepository repositorio;

    public Optional<Constancia> findBySolicitudId(Long solicitudId) {
        return repositorio.findBySolicitudId(solicitudId);
    }
}
