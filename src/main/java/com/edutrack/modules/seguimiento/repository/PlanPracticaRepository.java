package com.edutrack.modules.seguimiento.repository;

import com.edutrack.modules.seguimiento.entity.PlanPractica;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface PlanPracticaRepository extends JpaRepository<PlanPractica, Long> {
    Optional<PlanPractica> findBySolicitudId(Long solicitudId);
    List<PlanPractica> findByEstadoOrderByActualizadoEnAsc(PlanPractica.Estado estado);
}
