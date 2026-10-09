package com.edutrack.modules.solicitud.spi;

import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;

import java.util.Optional;

/** Lo que el módulo solicitud necesita de las evaluaciones (lo implementa evaluacion: EvaluacionApi). */
public interface ConsultaEvaluaciones {

    Optional<Evaluacion> findBySolicitudIdAndTipo(Long solicitudId, TipoEvaluacion tipo);
}
