package com.edutrack.modules.notificacion.service;

import com.edutrack.modules.notificacion.entity.Notificacion;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import java.io.UnsupportedEncodingException;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificacionService {

    private final JavaMailSender         mailSender;
    private final NotificacionRepository notificacionRepository;
    private final UsuarioRepository      usuarioRepository;

    @Async
    public void notificarCambioEstado(Solicitud solicitud) {
        try {
            String email       = solicitud.getEstudiante().getEmail();
            String nombre      = solicitud.getEstudiante().getNombre();
            String estado      = solicitud.getEstado().name();
            String empresa     = solicitud.getEmpresa().getNombre();
            String descripcion = buildDescripcionEstado(nombre, estado, empresa);
            enviarHtml(email,
                "EduTrack — Tu solicitud fue actualizada",
                buildNotificacionHtml("Actualización de solicitud", descripcion));
        } catch (Exception e) {
            log.warn("No se pudo enviar correo de cambio de estado: {}", e.getMessage());
        }
    }

    @Async
    public void notificarHorasCompletas(String email, String nombre) {
        try {
            String body = "Hola <strong>" + nombre + "</strong>,<br><br>"
                + "¡Felicitaciones! Has completado las horas mínimas requeridas "
                + "para tu práctica preprofesional.<br><br>"
                + "Ingresa a EduTrack para continuar con el proceso de cierre.";
            enviarHtml(email,
                "EduTrack — ¡Horas completadas!",
                buildNotificacionHtml("¡Horas completadas! 🎉", body));
        } catch (Exception e) {
            log.warn("No se pudo enviar correo de horas completas: {}", e.getMessage());
        }
    }

    @Async
    public void notificarConvenioVencimiento(String email, String nombreEmpresa,
                                              String fechaVencimiento) {
        try {
            String body = "El convenio de <strong>" + nombreEmpresa + "</strong> "
                + "con la Universidad Tecnológica del Perú vence el "
                + "<strong>" + fechaVencimiento + "</strong>.<br><br>"
                + "Contacte al coordinador académico para renovarlo.";
            enviarHtml(email,
                "EduTrack — Convenio próximo a vencer",
                buildNotificacionHtml("⚠️ Convenio por vencer", body));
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

    // ─── Internos ────────────────────────────────────────────────────────────

    private void enviarHtml(String to, String subject, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom("kafuusquiano@gmail.com", "EduTrack");
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setText(html, true);
            mailSender.send(message);
            log.info("Email '{}' enviado a: {}", subject, to);
        } catch (MessagingException | UnsupportedEncodingException e) {
            log.warn("Error enviando email: {}", e.getMessage());
        }
    }

    private String buildNotificacionHtml(String titulo, String cuerpo) {
        return """
            <div style="font-family:Inter,sans-serif;max-width:480px;margin:0 auto;
                        padding:40px 32px;border:1px solid #e5e7eb;border-radius:16px;background:#fff">
              <h2 style="font-size:22px;font-weight:700;color:#1e3a5f;margin:0 0 16px">EduTrack</h2>
              <h3 style="font-size:17px;color:#111827;margin:0 0 12px">%s</h3>
              <p style="color:#6b7280;font-size:14px;line-height:1.6;margin:0 0 24px">%s</p>
              <p style="color:#9ca3af;font-size:12px;margin:0">
                Este es un mensaje automático de EduTrack · UTP.
              </p>
            </div>
            """.formatted(titulo, cuerpo);
    }

    private String buildDescripcionEstado(String nombre, String estado, String empresa) {
        String texto = switch (estado) {
            case "APROBADA"   -> "Tu solicitud en <strong>" + empresa + "</strong> ha sido <strong>aprobada</strong>. Pronto serás contactado para iniciar.";
            case "RECHAZADA"  -> "Tu solicitud en <strong>" + empresa + "</strong> fue <strong>rechazada</strong>. Puedes enviar una nueva solicitud.";
            case "EN_CURSO"   -> "Tu práctica en <strong>" + empresa + "</strong> ha iniciado formalmente. ¡Mucho éxito!";
            case "FINALIZADA" -> "Tu práctica en <strong>" + empresa + "</strong> ha finalizado. Recuerda completar la evaluación.";
            default           -> "El estado de tu solicitud cambió a: <strong>" + estado + "</strong>.";
        };
        return "Hola <strong>" + nombre + "</strong>,<br><br>" + texto
             + "<br><br>Ingresa a EduTrack para más detalles.";
    }
}