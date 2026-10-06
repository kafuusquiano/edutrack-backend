package com.edutrack.modules.notificacion.repository;

import com.edutrack.modules.notificacion.entity.Notificacion;
import java.time.LocalDateTime;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface NotificacionRepository extends JpaRepository<Notificacion, Long> {
    List<Notificacion> findByUsuarioEmailOrderByCreadoEnDesc(String email);
    List<Notificacion> findByUsuarioId(Long usuarioId);
    List<Notificacion> findByUsuarioEmailAndLeidaFalse(String email);
    long countByUsuarioEmailAndLeidaFalse(String email);
    boolean existsByUsuarioIdAndMensajeAndCreadoEnAfter(Long usuarioId, String mensaje, LocalDateTime desde);
    List<Notificacion> findByUsuarioIdAndEnlaceAndLeidaFalse(Long usuarioId, String enlace);
    boolean existsByUsuarioIdAndTituloAndEnlaceAndLeidaFalse(Long usuarioId, String titulo, String enlace);
    List<Notificacion> findByUsuarioIdAndEnlaceStartingWithAndLeidaFalse(Long usuarioId, String prefijo);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    void deleteByEnlace(String enlace);

    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.transaction.annotation.Transactional
    void deleteByLeidaTrueAndCreadoEnBefore(LocalDateTime antes);
}