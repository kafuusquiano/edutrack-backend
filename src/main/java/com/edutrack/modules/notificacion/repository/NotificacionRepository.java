package com.edutrack.modules.notificacion.repository;

import com.edutrack.modules.notificacion.entity.Notificacion;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    List<Notificacion> findByUsuarioEmailOrderByCreadoEnDesc(String email);
    List<Notificacion> findByUsuarioEmailAndLeidaFalse(String email);
    long countByUsuarioEmailAndLeidaFalse(String email);
    boolean existsByUsuarioIdAndMensajeAndCreadoEnAfter(Long usuarioId, String mensaje, LocalDateTime desde);
}