package com.edutrack.modules.incidencia.service;

import com.edutrack.modules.incidencia.entity.Incidencia;
import com.edutrack.shared.incidencias.Incidencias;
import com.edutrack.shared.incidencias.TipoIncidencia;
import com.edutrack.shared.service.PlantillaCorreo;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

import static com.edutrack.shared.service.PlantillaCorreo.esc;

/**
 * Correos de incidencia. A diferencia de EmailService se envían de forma síncrona, pero siempre desde el hilo
 * de incidencias (nunca desde la petición del usuario): así se sabe si salieron y se anota en el registro.
 * Devuelven true si el servidor de correo aceptó el mensaje; si no, lo registran en el log y devuelven false.
 */
@Slf4j
@Component
@RequiredArgsConstructor
class CorreoIncidencias {

    private static final DateTimeFormatter FECHA = DateTimeFormatter
            .ofPattern("d 'de' MMMM 'de' yyyy 'a las' HH:mm", Locale.forLanguageTag("es-PE"));

    private final JavaMailSender mailSender;
    private final PlantillaCorreo plantilla;

    @Value("${app.mail.from}")
    private String remitente;
    @Value("${app.frontend-url}")
    private String frontendUrl;
    @Value("${app.contacto.email}")
    private String soporte;

    static String fechaLima(Incidencia i) {
        return i.getOcurridoEn().atZone(ZoneId.systemDefault()).withZoneSameInstant(Incidencias.ZONA_LIMA).format(FECHA);
    }

    // ─── Al usuario afectado (incidencias 1 y 2) ─────────────────────────────

    /**
     * @param queHacias   qué estaba haciendo ("registrabas horas")
     * @param practicante nombre del estudiante (solo constancia)
     */
    boolean alUsuario(String destinatario, String nombre, Incidencia i, String queHacias, boolean consulta, String practicante) {
        boolean constancia = i.getTipo() == TipoIncidencia.CONSTANCIA_NO_EMITIDA;
        String fecha = fechaLima(i);
        String asunto = (constancia ? "EduTrack — No pudimos finalizar la práctica (" : "EduTrack — No pudimos completar tu operación (")
                + i.getCodigo() + ")";

        String quePaso = constancia
            ? "No pudimos finalizar la práctica" + (practicante != null ? " de <strong>" + esc(practicante) + "</strong>" : "")
                + " porque falló la emisión de su constancia. No fue por algo que hiciste."
            : "El sistema tuvo un error inesperado y la operación no se completó. No fue por algo que hiciste.";
        String datos = constancia
            ? "La práctica sigue en curso y no se perdió nada: no se guardó ningún cambio."
            : consulta
                ? "No se modificó ningún dato: solo no se pudo mostrar la información."
                : "No se guardó ningún cambio de esa operación: tu información está como estaba antes de intentarlo.";
        String reintento = constancia ? "Vuelve a finalizarla en unos minutos." : "Vuelve a intentarlo en unos minutos.";

        String contenido = seccion("Qué pasó", quePaso)
                + seccion("Tus datos", datos)
                + seccion("Qué puedes hacer", "1. " + reintento + "<br>2. Si vuelve a ocurrir, escríbenos indicando el código de abajo.")
                + plantilla.buildReferencia("Código de incidencia", i.getCodigo(), "Ocurrió el " + fecha + " (hora de Lima)")
                + plantilla.boton(frontendUrl + "/login", "Volver a EduTrack")
                + enlaceSoporte(i, fecha);
        String pie = "<p style='margin:16px 0 0;color:#4A5468;font-size:12px;'>Si el problema se repite en los próximos "
                + i.getTipo().ventanaMinutos + " minutos no te enviaremos otro correo; seguimos registrándolo.</p>";

        String html = plantilla.buildEmail(
                constancia ? "No pudimos finalizar la práctica" : "No pudimos completar tu operación",
                "Hola <strong>" + esc(nombre) + "</strong>, algo falló en EduTrack mientras " + esc(queHacias) + ".",
                contenido, pie, null);
        return enviar(destinatario, asunto, html, i);
    }

    // ─── Al dueño de la plataforma (incidencias 4 a 7) ────────────────────────

    boolean operativa(String destinatario, Incidencia i, String institucion, long vecesEnVentana) {
        TipoIncidencia t = i.getTipo();
        String fecha = fechaLima(i);
        String asunto = "[EduTrack · Incidencia] " + t.descripcion + " (" + i.getCodigo() + ")";
        String contenido = seccion("Qué pasó", esc(t.descripcion) + ".")
                + seccion("Dónde", "Operación: <strong>" + esc(i.getOperacion()) + "</strong><br>Institución: "
                        + (institucion != null ? esc(institucion) : "— (ninguna en concreto)"))
                + (i.getDetalle() != null ? seccion("Detalle técnico",
                        "<span style='font-family:monospace;font-size:13px;word-break:break-word;'>" + esc(i.getDetalle()) + "</span>") : "")
                + plantilla.buildReferencia("Código de incidencia", i.getCodigo(), "Ocurrió el " + fecha + " (hora de Lima)");
        String pie = "<p style='margin:16px 0 0;color:#1A1F2E;font-size:13px;'><strong>Esta incidencia ocurrió "
                + vecesEnVentana + (vecesEnVentana == 1 ? " vez" : " veces") + " en los últimos " + t.ventanaMinutos
                + " minutos.</strong> No se enviará otro aviso de esta causa hasta que pase ese tiempo.</p>";
        String html = plantilla.buildEmail("Incidencia: " + esc(t.descripcion), "Aviso automático para el equipo de EduTrack.",
                contenido, pie, null);
        return enviar(destinatario, asunto, html, i);
    }

    // ─── Piezas ───────────────────────────────────────────────────────────────

    private static String seccion(String titulo, String texto) {
        return "<p style='margin:0 0 4px;color:#1A1F2E;font-size:14px;font-weight:700;'>" + titulo + "</p>"
             + "<p style='margin:0 0 16px;color:#1A1F2E;font-size:14px;line-height:1.6;'>" + texto + "</p>";
    }

    /** mailto con el código en el asunto y en el cuerpo (muchos borran el asunto al escribir) */
    private String enlaceSoporte(Incidencia i, String fecha) {
        String cuerpo = "Código de incidencia: " + i.getCodigo() + "\nOcurrió el " + fecha + " (hora de Lima)\n\n"
                + "Cuéntanos qué estabas haciendo:\n";
        String mailto = "mailto:" + soporte + "?subject=" + url("Incidencia " + i.getCodigo()) + "&body=" + url(cuerpo);
        return "<p style='margin:12px 0 0;text-align:center;font-size:13px;'>"
             + "<a href='" + esc(mailto) + "' style='color:#0053F4;font-weight:600;'>Contactar a soporte</a></p>";
    }

    private static String url(String s) {
        return URLEncoder.encode(s, StandardCharsets.UTF_8).replace("+", "%20");
    }

    private boolean enviar(String destinatario, String asunto, String html, Incidencia i) {
        try {
            MimeMessage m = mailSender.createMimeMessage();
            MimeMessageHelper h = new MimeMessageHelper(m, true, "UTF-8");
            h.setFrom(remitente, "EduTrack");
            h.setTo(destinatario);
            h.setSubject(asunto);
            h.setText(PlantillaCorreo.textoPlano(html), html);
            mailSender.send(m);
            return true;
        } catch (Exception e) {
            // No falla en silencio: queda en el log y la incidencia queda como FALLIDO
            log.error("No se pudo enviar el correo de la incidencia {} ({}): {}", i.getCodigo(), i.getTipo(), e.getMessage());
            return false;
        }
    }
}
