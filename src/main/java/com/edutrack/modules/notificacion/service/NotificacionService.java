package com.edutrack.modules.notificacion.service;
// Envío de correos SMTP: aprobación, alertas de horas, vencimiento
import com.edutrack.modules.solicitud.entity.Solicitud;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.SimpleMailMessage;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificacionService {

    private final JavaMailSender mailSender;

    @Async
    public void notificarCambioEstado(Solicitud solicitud) {
        try {
            String email = solicitud.getEstudiante().getEmail();
            String estado = solicitud.getEstado().name();
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(email);
            msg.setSubject("EduTrack — Tu solicitud fue actualizada");
            msg.setText("Hola " + solicitud.getEstudiante().getNombre() + ",\n\n"
                    + "El estado de tu solicitud de práctica ha cambiado a: " + estado + "\n\n"
                    + "Ingresa a EduTrack para más detalles.\n\nSaludos,\nEquipo EduTrack");
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo: {}", e.getMessage());
        }
    }

    @Async
    public void notificarHorasCompletas(String email, String nombre) {
        try {
            SimpleMailMessage msg = new SimpleMailMessage();
            msg.setTo(email);
            msg.setSubject("EduTrack — ¡Horas completadas!");
            msg.setText("Hola " + nombre + ",\n\n"
                    + "¡Felicitaciones! Has completado las horas mínimas requeridas.\n\n"
                    + "Ingresa a EduTrack para continuar con el proceso.\n\nSaludos,\nEquipo EduTrack");
            mailSender.send(msg);
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo: {}", e.getMessage());
        }
    }
}