package com.edutrack.modules.asistente.repository;

import com.edutrack.modules.asistente.entity.AsistenteConfig;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AsistenteConfigRepository extends JpaRepository<AsistenteConfig, Long> {
    Optional<AsistenteConfig> findByUsuarioId(Long usuarioId);
    Optional<AsistenteConfig> findByUsuarioEmail(String email);
}