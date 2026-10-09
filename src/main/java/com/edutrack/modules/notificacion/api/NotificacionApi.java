package com.edutrack.modules.notificacion.api;

import com.edutrack.modules.notificacion.entity.Notificacion;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Notificacion para los demás módulos (comunicacion, curriculum, privacidad).
 * Otros módulos no usan NotificacionRepository directamente: así el módulo notificacion controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class NotificacionApi {

    private final NotificacionRepository repositorio;

    public void deleteAll(Iterable<? extends Notificacion> entidades) {
        repositorio.deleteAll(entidades);
    }

    public void deleteByEnlace(String enlace) {
        repositorio.deleteByEnlace(enlace);
    }

    public void deleteByLeidaTrueAndCreadoEnBefore(LocalDateTime antes) {
        repositorio.deleteByLeidaTrueAndCreadoEnBefore(antes);
    }

    public boolean existsByUsuarioIdAndMensajeAndCreadoEnAfter(Long usuarioId, String mensaje, LocalDateTime desde) {
        return repositorio.existsByUsuarioIdAndMensajeAndCreadoEnAfter(usuarioId, mensaje, desde);
    }

    public List<Notificacion> findByUsuarioId(Long usuarioId) {
        return repositorio.findByUsuarioId(usuarioId);
    }

    public List<Notificacion> findByUsuarioIdAndEnlaceAndLeidaFalse(Long usuarioId, String enlace) {
        return repositorio.findByUsuarioIdAndEnlaceAndLeidaFalse(usuarioId, enlace);
    }

    public List<Notificacion> saveAll(Iterable<Notificacion> entidades) {
        return repositorio.saveAll(entidades);
    }
}
