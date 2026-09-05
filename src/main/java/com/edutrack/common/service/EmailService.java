// src/main/java/com/edutrack/common/service/EmailService.java
package com.edutrack.common.service;

import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;

@Service
@RequiredArgsConstructor
@Slf4j
public class EmailService {

    private final JavaMailSender mailSender;

    // ─── Código de verificación (cambio password desde perfil) ──────────────
    public void enviarCodigoVerificacion(String destinatario, String codigo) {
        String asunto = "EduTrack — Código de verificación";
        String html   = buildCodigoHtml(codigo,
                "Cambio de contraseña",
                "Usa el siguiente código para confirmar tu cambio de contraseña.");
        enviar(destinatario, asunto, html);
    }

    // ─── Código de recuperación (olvidé mi contraseña) ──────────────────────
    public void enviarCodigoRecuperacion(String destinatario, String codigo) {
        String asunto = "EduTrack — Recuperar contraseña";
        String html   = buildCodigoHtml(codigo,
                "Recuperar contraseña",
                "Recibimos una solicitud para restablecer tu contraseña. Usa el siguiente código:");
        enviar(destinatario, asunto, html);
    }

    // ─── Bienvenida al registrarse ───────────────────────────────────────────
    public void enviarBienvenida(String destinatario, String nombre, String rol) {
        String asunto = "¡Bienvenido/a a EduTrack!";
        String rolLabel = switch (rol) {
            case "ESTUDIANTE"  -> "Estudiante";
            case "EMPRESA"     -> "Empresa";
            case "COORDINADOR" -> "Coordinador";
            default            -> rol;
        };
        String html = """
            <div style="font-family:Inter,sans-serif;max-width:480px;margin:0 auto;
                        padding:40px 32px;border:1px solid #e5e7eb;border-radius:16px;background:#fff">
              <h2 style="font-size:22px;font-weight:700;color:#1e3a5f;margin:0 0 16px">
                EduTrack
              </h2>
              <h3 style="font-size:18px;color:#111827;margin:0 0 8px">
                ¡Bienvenido/a, %s!
              </h3>
              <p style="color:#6b7280;font-size:14px;margin:0 0 16px">
                Tu cuenta ha sido creada exitosamente como <strong>%s</strong>.
                Ya puedes ingresar a la plataforma y comenzar a gestionar tus prácticas preprofesionales.
              </p>
              <div style="background:#eff6ff;border-radius:10px;padding:16px;margin-bottom:24px">
                <p style="color:#1e40af;font-size:13px;font-weight:600;margin:0">
                  💡 Consejo: Completa tu perfil para aprovechar todas las funcionalidades.
                </p>
              </div>
              <p style="color:#9ca3af;font-size:13px;margin:0">
                Si no creaste esta cuenta, ignora este correo.
              </p>
            </div>
            """.formatted(nombre, rolLabel);
        enviar(destinatario, asunto, html);
    }

    // ─── Confirmación de cambio de contraseña ────────────────────────────────
    public void enviarPasswordCambiado(String destinatario, String nombre) {
        String asunto = "EduTrack — Tu contraseña fue cambiada";
        String html   = """
            <div style="font-family:Inter,sans-serif;max-width:480px;margin:0 auto;
                        padding:40px 32px;border:1px solid #e5e7eb;border-radius:16px;background:#fff">
              <h2 style="font-size:22px;font-weight:700;color:#1e3a5f;margin:0 0 16px">
                EduTrack
              </h2>
              <h3 style="font-size:18px;color:#111827;margin:0 0 8px">
                Contraseña actualizada
              </h3>
              <p style="color:#6b7280;font-size:14px;margin:0 0 16px">
                Hola <strong>%s</strong>, tu contraseña fue cambiada exitosamente.
              </p>
              <div style="background:#f0fdf4;border-radius:10px;padding:16px;margin-bottom:24px;
                          border:1px solid #bbf7d0">
                <p style="color:#16a34a;font-size:13px;font-weight:600;margin:0">
                  ✅ Cambio realizado el %s
                </p>
              </div>
              <p style="color:#6b7280;font-size:13px;margin:0 0 8px">
                Si no realizaste este cambio, contacta al soporte inmediatamente.
              </p>
            </div>
            """.formatted(nombre, java.time.LocalDate.now()
                .format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")));
        enviar(destinatario, asunto, html);
    }

    
    // ─── Verificación de email al registrarse ────────────────────────────────
    public void enviarVerificacionEmail(String destinatario, String codigo) {
        String asunto = "EduTrack — Verifica tu correo electrónico";
        String html   = """
            <div style="font-family:Inter,sans-serif;max-width:480px;margin:0 auto;
                        padding:40px 32px;border:1px solid #e5e7eb;border-radius:16px;background:#fff">
              <h2 style="font-size:22px;font-weight:700;color:#1e3a5f;margin:0 0 16px">
                EduTrack
              </h2>
              <h3 style="font-size:18px;color:#111827;margin:0 0 8px">
                Verifica tu correo electrónico
              </h3>
              <p style="color:#6b7280;font-size:14px;margin:0 0 24px">
                Gracias por registrarte. Usa el siguiente código para activar tu cuenta.
                Válido por <strong>15 minutos</strong>.
              </p>
              <div style="background:#eff6ff;border-radius:12px;padding:24px;
                          text-align:center;margin-bottom:24px;border:1px solid #bfdbfe">
                <span style="font-size:40px;font-weight:800;letter-spacing:12px;color:#1a56db">
                  %s
                </span>
              </div>
              <p style="color:#9ca3af;font-size:13px;margin:0">
                Si no creaste una cuenta en EduTrack, ignora este correo.
              </p>
            </div>
            """.formatted(codigo);
        enviar(destinatario, asunto, html);
    }
 
    // ─── Código de verificación en 2 pasos (2FA) ─────────────────────────────
    public void enviarCodigo2FA(String destinatario, String codigo) {
        String asunto = "EduTrack — Código de acceso";
        String html   = """
            <div style="font-family:Inter,sans-serif;max-width:480px;margin:0 auto;
                        padding:40px 32px;border:1px solid #e5e7eb;border-radius:16px;background:#fff">
              <h2 style="font-size:22px;font-weight:700;color:#1e3a5f;margin:0 0 16px">
                EduTrack
              </h2>
              <h3 style="font-size:18px;color:#111827;margin:0 0 8px">
                Verificación en 2 pasos
              </h3>
              <p style="color:#6b7280;font-size:14px;margin:0 0 24px">
                Alguien está intentando iniciar sesión en tu cuenta. Usa este código para confirmar
                que eres tú. Válido por <strong>10 minutos</strong>.
              </p>
              <div style="background:#f0fdf4;border-radius:12px;padding:24px;
                          text-align:center;margin-bottom:24px;border:1px solid #bbf7d0">
                <span style="font-size:40px;font-weight:800;letter-spacing:12px;color:#16a34a">
                  %s
                </span>
              </div>
              <p style="color:#9ca3af;font-size:13px;margin:0">
                Si no intentaste iniciar sesión, cambia tu contraseña inmediatamente.
              </p>
            </div>
            """.formatted(codigo);
        enviar(destinatario, asunto, html);
    }
    

    // ─── Internos ────────────────────────────────────────────────────────────

    private String buildCodigoHtml(String codigo, String titulo, String descripcion) {
        return """
            <div style="font-family:Inter,sans-serif;max-width:480px;margin:0 auto;
                        padding:40px 32px;border:1px solid #e5e7eb;border-radius:16px;background:#fff">
              <h2 style="font-size:22px;font-weight:700;color:#1e3a5f;margin:0 0 16px">
                EduTrack
              </h2>
              <h3 style="font-size:18px;color:#111827;margin:0 0 8px">%s</h3>
              <p style="color:#6b7280;font-size:14px;margin:0 0 24px">%s</p>
              <div style="background:#f3f4f6;border-radius:12px;padding:24px;
                          text-align:center;margin-bottom:24px">
                <span style="font-size:40px;font-weight:800;letter-spacing:12px;color:#1e3a5f">
                  %s
                </span>
              </div>
              <p style="color:#9ca3af;font-size:13px;margin:0">
                ⏱ Válido por <strong>10 minutos</strong>.
                Si no solicitaste este cambio, ignora este correo.
              </p>
            </div>
            """.formatted(titulo, descripcion, codigo);
    }

    private void enviar(String destinatario, String asunto, String html) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom("kafuusquiano@gmail.com", "EduTrack");
            helper.setTo(destinatario);
            helper.setSubject(asunto);
            helper.setText(html, true);
            mailSender.send(message);
            log.info("Email '{}' enviado a: {}", asunto, destinatario);
        } catch (MessagingException | UnsupportedEncodingException e) {
            log.error("Error enviando email a {}: {}", destinatario, e.getMessage());
            throw new RuntimeException("No se pudo enviar el correo");
        }
    }
}