package com.edutrack.modules.comunicacion.repository;

import com.edutrack.modules.comunicacion.entity.ConversacionLectura;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface ConversacionLecturaRepository extends JpaRepository<ConversacionLectura, Long> {
    Optional<ConversacionLectura> findByConversacionIdAndUsuarioId(Long conversacionId, Long usuarioId);
    List<ConversacionLectura> findByConversacionId(Long conversacionId);
    List<ConversacionLectura> findByUsuarioId(Long usuarioId);
}
