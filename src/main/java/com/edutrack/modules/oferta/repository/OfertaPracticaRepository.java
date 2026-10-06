package com.edutrack.modules.oferta.repository;

import com.edutrack.modules.oferta.entity.OfertaPractica;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface OfertaPracticaRepository extends JpaRepository<OfertaPractica, Long> {
    List<OfertaPractica> findAllByOrderByCreadoEnDesc();
    List<OfertaPractica> findByEmpresaIdOrderByCreadoEnDesc(Long empresaId);
    List<OfertaPractica> findByEstadoAndCierrePostulacionGreaterThanEqualOrderByCreadoEnDesc(
            OfertaPractica.Estado estado, LocalDate desde);
    List<OfertaPractica> findByEstadoAndCierrePostulacionBetween(OfertaPractica.Estado estado, LocalDate desde, LocalDate hasta);
}
