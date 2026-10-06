package com.edutrack.modules.comunicacion.repository;

import com.edutrack.modules.comunicacion.entity.Aviso;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AvisoRepository extends JpaRepository<Aviso, Long> {
    List<Aviso> findByAutorIdOrderByCreadoEnDesc(Long autorId);
    List<Aviso> findByCreadoEnBefore(LocalDateTime antes);
}
