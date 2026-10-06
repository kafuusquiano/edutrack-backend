package com.edutrack.modules.seguimiento.repository;

import com.edutrack.modules.seguimiento.entity.InformeSemanal;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InformeSemanalRepository extends JpaRepository<InformeSemanal, Long> {
    List<InformeSemanal> findBySolicitudIdOrderBySemanaInicioDesc(Long solicitudId);
    Optional<InformeSemanal> findBySolicitudIdAndSemanaInicio(Long solicitudId, LocalDate semanaInicio);
    List<InformeSemanal> findBySolicitudIdInAndEstadoOrderBySemanaInicioAsc(Collection<Long> solicitudIds, InformeSemanal.Estado estado);
    long countBySolicitudId(Long solicitudId);
}
