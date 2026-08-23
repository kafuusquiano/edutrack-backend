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
            String email  = solicitud.getEstudiante().getEmail();
            String nombre = solicitud.getEstudiante().getNombre();
            String estado = solicitud.getEstado().name();

            String asunto  = "EduTrack — Tu solicitud fue actualizada";
            String mensaje = buildMensajeCambioEstado(nombre, estado,
                    solicitud.getEmpresa().getNombre());

            enviarCorreo(email, asunto, mensaje);
        } catch (Exception e) {
            log.warn("No se pudo enviar correo de cambio de estado: {}", e.getMessage());
        }
    }

    @Async
    public void notificarHorasCompletas(String email, String nombre) {
        try {
            String asunto  = "EduTrack — ¡Horas completadas!";
            String mensaje = "Hola " + nombre + ",\n\n"
                    + "¡Felicitaciones! Has completado las horas mínimas requeridas "
                    + "para tu práctica preprofesional.\n\n"
                    + "Ingresa a EduTrack para continuar con el proceso de cierre.\n\n"
                    + "Saludos,\nEquipo EduTrack";
            enviarCorreo(email, asunto, mensaje);
        } catch (Exception e) {
            log.warn("No se pudo enviar correo de horas completas: {}", e.getMessage());
        }
    }

    @Async
    public void notificarConvenioVencimiento(String email, String nombreEmpresa,
                                              String fechaVencimiento) {
        try {
            String asunto  = "EduTrack — Convenio próximo a vencer";
            String mensaje = "Estimado(a),\n\n"
                    + "El convenio de " + nombreEmpresa + " con la Universidad Tecnológica "
                    + "del Perú vence el " + fechaVencimiento + ".\n\n"
                    + "Contacte al coordinador académico para renovarlo.\n\n"
                    + "Saludos,\nEquipo EduTrack";
            enviarCorreo(email, asunto, mensaje);
        } catch (Exception e) {
            log.warn("No se pudo enviar alerta de vencimiento: {}", e.getMessage());
        }
    }

    private void enviarCorreo(String to, String subject, String text) {
        SimpleMailMessage msg = new SimpleMailMessage();
        msg.setTo(to);
        msg.setSubject(subject);
        msg.setText(text);
        mailSender.send(msg);
        log.info("Correo enviado a: {}", to);
    }

    private String buildMensajeCambioEstado(String nombre, String estado, String empresa) {
        String descripcion = switch (estado) {
            case "APROBADA"   -> "Tu solicitud en " + empresa + " ha sido aprobada. Pronto serás contactado para iniciar.";
            case "RECHAZADA"  -> "Lamentablemente tu solicitud en " + empresa + " fue rechazada. Puedes enviar una nueva solicitud.";
            case "EN_CURSO"   -> "Tu práctica en " + empresa + " ha iniciado formalmente. ¡Mucho éxito!";
            case "FINALIZADA" -> "Tu práctica en " + empresa + " ha finalizado. Recuerda completar la evaluación.";
            default           -> "El estado de tu solicitud cambió a: " + estado;
        };

        return "Hola " + nombre + ",\n\n"
                + descripcion + "\n\n"
                + "Ingresa a EduTrack para más detalles.\n\n"
                + "Saludos,\nEquipo EduTrack";
    }
}