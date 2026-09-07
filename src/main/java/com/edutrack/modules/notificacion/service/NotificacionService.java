package com.edutrack.modules.notificacion.service;

import com.edutrack.common.service.EmailService;
import com.edutrack.modules.notificacion.entity.Notificacion;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificacionService {

    private final EmailService           emailService;
    private final NotificacionRepository notificacionRepository;
    private final UsuarioRepository      usuarioRepository;

    @Async
    public void notificarCambioEstado(Solicitud solicitud) {
        try {
            String email   = solicitud.getEstudiante().getEmail();
            String nombre  = solicitud.getEstudiante().getNombre();
            String estado  = solicitud.getEstado().name();
            String empresa = solicitud.getEmpresa().getNombre();

            emailService.enviarNotificacionSolicitud(email, nombre, estado, empresa);

            guardar(
                solicitud.getEstudiante().getId(),
                "Solicitud actualizada",
                "Tu solicitud en " + empresa + " cambió a estado: " + estado,
                "INFO"
            );
        } catch (Exception e) {
            log.warn("No se pudo notificar cambio de estado: {}", e.getMessage());
        }
    }

    @Async
    public void notificarHorasCompletas(String email, String nombre, Long usuarioId) {
        try {
            emailService.enviarHorasCompletas(email, nombre);

            guardar(usuarioId,
                "¡Horas completadas! 🎉",
                "Has completado las horas mínimas requeridas. ¡Felicitaciones!",
                "EXITO");
        } catch (Exception e) {
            log.warn("No se pudo notificar horas completas: {}", e.getMessage());
        }
    }

    @Async
    public void notificarConvenioVencimiento(String email, String nombreEmpresa,
                                              String fechaVencimiento, Long usuarioId) {
        try {
            emailService.enviarAlertaConvenio(email, nombreEmpresa, fechaVencimiento);

            if (usuarioId != null) {
                guardar(usuarioId,
                    "⚠️ Convenio por vencer",
                    "El convenio con " + nombreEmpresa + " vence el " + fechaVencimiento,
                    "ALERTA");
            }
        } catch (Exception e) {
            log.warn("No se pudo enviar alerta de vencimiento: {}", e.getMessage());
        }
    }

    @Transactional
    public void guardar(Long usuarioId, String titulo, String mensaje, String tipo) {
        usuarioRepository.findById(usuarioId).ifPresent(usuario -> {
            Notificacion n = Notificacion.builder()
                    .usuario(usuario)
                    .titulo(titulo)
                    .mensaje(mensaje)
                    .tipo(tipo)
                    .leida(false)
                    .build();
            notificacionRepository.save(n);
        });
    }
}