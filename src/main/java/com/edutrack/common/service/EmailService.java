package com.edutrack.common.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    public void enviarCodigoVerificacion(String destinatario, String codigo) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setTo(destinatario);
            helper.setSubject("EduTrack — Código de verificación");
            helper.setText(buildHtml(codigo), true);
            mailSender.send(message);
            log.info("Código de verificación enviado a: {}", destinatario);
        } catch (MessagingException e) {
            log.error("Error enviando email a {}: {}", destinatario, e.getMessage());
            throw new RuntimeException("No se pudo enviar el correo de verificación");
        }
    }

    private String buildHtml(String codigo) {
        return """
            <div style="font-family:Inter,sans-serif;max-width:480px;margin:0 auto;
                        padding:40px 32px;border:1px solid #e5e7eb;border-radius:16px;background:#fff">
              <div style="display:flex;align-items:center;gap:10px;margin-bottom:24px">
                <span style="font-size:22px;font-weight:700;color:#1e3a5f">EduTrack</span>
              </div>
              <h2 style="font-size:18px;color:#111827;margin:0 0 8px">Cambio de contraseña</h2>
              <p style="color:#6b7280;font-size:14px;margin:0 0 24px">
                Usa el siguiente código para confirmar tu cambio de contraseña.
              </p>
              <div style="background:#f3f4f6;border-radius:12px;padding:24px;text-align:center;margin-bottom:24px">
                <span style="font-size:40px;font-weight:800;letter-spacing:12px;color:#1e3a5f">%s</span>
              </div>
              <p style="color:#9ca3af;font-size:13px;margin:0">
                ⏱ Válido por <strong>10 minutos</strong>. Si no solicitaste este cambio, ignora este correo.
              </p>
            </div>
            """.formatted(codigo);
    }
}