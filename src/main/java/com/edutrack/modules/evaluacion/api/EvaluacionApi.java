package com.edutrack.modules.evaluacion.api;

import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import com.edutrack.modules.evaluacion.repository.EvaluacionRepository;
import java.util.List;
import java.util.Optional;
import com.edutrack.modules.solicitud.spi.ConsultaEvaluaciones;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Evaluacion para los demás módulos (constancia, privacidad, reporte, solicitud).
 * Otros módulos no usan EvaluacionRepository directamente: así el módulo evaluacion controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class EvaluacionApi implements ConsultaEvaluaciones {

    private final EvaluacionRepository repositorio;

    public List<Evaluacion> findBySolicitudId(Long solicitudId) {
        return repositorio.findBySolicitudId(solicitudId);
    }

    public Optional<Evaluacion> findBySolicitudIdAndTipo(Long solicitudId, TipoEvaluacion tipo) {
        return repositorio.findBySolicitudIdAndTipo(solicitudId, tipo);
    }
}
