package com.edutrack.modules.comunicacion.repository;

import com.edutrack.modules.comunicacion.entity.Adjunto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface AdjuntoRepository extends JpaRepository<Adjunto, Long> {
    List<Adjunto> findByAvisoIdIn(Collection<Long> avisoIds);
    List<Adjunto> findByAvisoId(Long avisoId);
    List<Adjunto> findByMensajeIdIn(Collection<Long> mensajeIds);
    List<Adjunto> findByMensajeId(Long mensajeId);
    List<Adjunto> findByMensajeConversacionId(Long conversacionId);
}
