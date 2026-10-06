package com.edutrack.modules.constancia.repository;

import com.edutrack.modules.constancia.entity.Constancia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface ConstanciaRepository extends JpaRepository<Constancia, Long> {
    Optional<Constancia> findBySolicitudId(Long solicitudId);
    Optional<Constancia> findByCodigo(String codigo);
    boolean existsByCodigo(String codigo);
}
