package com.edutrack.modules.seguimiento.api;

import com.edutrack.modules.seguimiento.entity.PlanPractica;
import com.edutrack.modules.seguimiento.repository.PlanPracticaRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado PlanPractica para los demás módulos (privacidad, reporte).
 * Otros módulos no usan PlanPracticaRepository directamente: así el módulo seguimiento controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class PlanPracticaApi {

    private final PlanPracticaRepository repositorio;

    public Optional<PlanPractica> findBySolicitudId(Long solicitudId) {
        return repositorio.findBySolicitudId(solicitudId);
    }
}
