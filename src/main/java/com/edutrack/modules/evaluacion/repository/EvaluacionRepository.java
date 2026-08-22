package com.edutrack.modules.evaluacion.repository;
// Consultas JPA de evaluaciones
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface EvaluacionRepository extends JpaRepository<Evaluacion, Long> {
    List<Evaluacion> findBySolicitudId(Long solicitudId);
    Optional<Evaluacion> findBySolicitudIdAndTipo(Long solicitudId, TipoEvaluacion tipo);
}