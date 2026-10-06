package com.edutrack.modules.comunicacion.repository;

import com.edutrack.modules.comunicacion.entity.CanalConversacion;
import com.edutrack.modules.comunicacion.entity.Conversacion;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface ConversacionRepository extends JpaRepository<Conversacion, Long> {
    Optional<Conversacion> findBySolicitudIdAndCanal(Long solicitudId, CanalConversacion canal);
    List<Conversacion> findBySolicitudIdIn(Collection<Long> solicitudIds);
    List<Conversacion> findByUltimoMensajeEnBefore(LocalDateTime antes);
}
