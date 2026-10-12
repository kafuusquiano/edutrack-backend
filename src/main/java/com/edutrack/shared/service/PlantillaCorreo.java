package com.edutrack.shared.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;

/**
 * Piezas HTML de los correos de EduTrack (cabecera con logo, caja de código, alerta, botón y pie) y su versión en
 * texto plano. Sin estado ni envío: la usan EmailService (envío en segundo plano) y los correos de incidencia (que
 * necesitan saber si el envío funcionó). Los estilos van en línea porque así lo exigen los clientes de correo.
 *
 * <p>Colores: los mismos del sistema de diseño del frontend (src/shared/styles/tokens.css). Todo texto cumple
 * contraste AA (4,5:1) sobre su fondo. La cabecera es marina con las franjas de las tres partes de una práctica.</p>
 */
@Component
public class PlantillaCorreo {

    public static final String PIE_NO_RESPONDER =
            "Este correo fue enviado automáticamente por EduTrack.<br>\n                          Por favor no respondas a este mensaje.";

    // Paleta (tokens --ds-*)
    public static final String MARINO      = "#011961";   // --ds-marca-900
    public static final String PRIMARIO    = "#0053F4";   // --ds-marca-500
    public static final String TEXTO       = "#1A1F2E";   // --ds-texto
    public static final String TEXTO_2     = "#4A5468";   // --ds-texto-2
    public static final String TEXTO_3     = "#5F6B80";   // --ds-texto-3
    public static final String LINEA       = "#DDE3EC";   // --ds-linea
    public static final String FONDO       = "#F4F6FA";   // --ds-fondo
    public static final String SUPERFICIE_2 = "#F7F9FF";  // --ds-superficie-2
    private static final String EMPRESA    = "#5B3CC4";   // --ds-parte-empresa
    private static final String ESTUDIANTE = "#2E9BD6";   // --ds-parte-estudiante

    /** Tono de una alerta: texto y fondo de los estados del sistema */
    public enum Tono {
        OK("#12704A", "#E3F4EC"), PENDIENTE("#8A5300", "#FFF4D6"), PELIGRO("#B42318", "#FDE8E6"), INFO("#0043C4", "#E6EEFF");
        final String color; final String fondo;
        Tono(String color, String fondo) { this.color = color; this.fondo = fondo; }
    }

    // Logo de la cabecera: 144×144 px (2× de los 72 px que se muestran) transformado por Cloudinary desde el
    // original: ~8 KB en lugar de 1 MB por correo. Configurable (MAIL_LOGO_URL) para usar otro alojamiento
    @Value("${app.mail.logo-url}")
    private String logoSrc;

    /**
     * Caja con un identificador para citar (p. ej. el código de una incidencia). Mismo estilo que la caja de
     * código, con letra más pequeña: un identificador largo debe caber en el móvil.
     */
    public String buildReferencia(String etiqueta, String valor, String nota) {
        return """
            <div style='background:%s;border:1px solid %s;border-radius:10px;
                        padding:20px 24px;text-align:center;margin:24px 0;'>
              <p style='margin:0 0 6px;font-size:12px;font-weight:700;
                         color:%s;letter-spacing:1px;text-transform:uppercase;'>%s</p>
              <span style='font-size:22px;font-weight:800;letter-spacing:2px;color:%s;
                           font-family:Consolas,monospace;word-break:break-all;'>%s</span>
              <p style='margin:8px 0 0;font-size:13px;color:%s;'>%s</p>
            </div>
            """.formatted(SUPERFICIE_2, LINEA, TEXTO_3, etiqueta, MARINO, valor, TEXTO_2, nota);
    }

    public String boton(String enlace, String texto) {
        return """
            <div style='text-align:center;margin:24px 0 4px;'>
              <a href='%s' style='display:inline-block;background:%s;color:#ffffff;text-decoration:none;
                                  font-weight:600;font-size:15px;padding:13px 28px;border-radius:6px;'>%s</a>
            </div>
            """.formatted(enlace, PRIMARIO, texto);
    }

    // ══════════════════════════════════════════════════════════════════
    //  CONSTRUCTORES INTERNOS
    // ══════════════════════════════════════════════════════════════════

    /** Caja del código de un solo uso (verificación, 2 pasos, contraseña, invitación, eliminación). */
    public String buildCodigo(String codigo) {
        return """
            <div style='background:%s;border:1px solid %s;border-radius:10px;
                        padding:24px;text-align:center;margin:24px 0;'>
              <p style='margin:0 0 8px;font-size:12px;font-weight:700;
                         color:%s;letter-spacing:1px;text-transform:uppercase;'>
                Código de verificación
              </p>
              <span style='font-size:40px;font-weight:800;letter-spacing:12px;
                           color:%s;font-family:Consolas,monospace;'>%s</span>
            </div>
            """.formatted(SUPERFICIE_2, LINEA, TEXTO_3, MARINO, codigo);
    }

    public String buildAlerta(String titulo, String mensaje, Tono tono) {
        return """
            <div style='background:%s;border-radius:8px;padding:14px 18px;margin-top:20px;'>
              <p style='margin:0 0 4px;font-size:14px;font-weight:700;color:%s;'>%s</p>
              <p style='margin:0;font-size:13px;color:%s;line-height:1.5;'>%s</p>
            </div>
            """.formatted(tono.fondo, tono.color, titulo, TEXTO, mensaje);
    }

    /** Párrafo de nota bajo el contenido (expira en…, si no fuiste tú…) */
    public static String nota(String html) {
        return "<p style='margin:0 0 8px;color:" + TEXTO_2 + ";font-size:13px;line-height:1.5;'>" + html + "</p>";
    }

    /** Párrafo del cuerpo */
    public static String parrafo(String html) {
        return "<p style='margin:0 0 16px;color:" + TEXTO + ";font-size:15px;line-height:1.6;'>" + html + "</p>";
    }

    public String buildEmail(String titulo, String subtitulo,
                               String contenido, String pieTexto, String alertaExtra) {
        String subtituloHtml = subtitulo != null
            ? "<p style='margin:8px 0 0;color:" + TEXTO_2 + ";font-size:15px;line-height:1.5;'>" + subtitulo + "</p>"
            : "";
        String alertaHtml = alertaExtra != null ? alertaExtra : "";
        // Lo que muestra la bandeja junto al asunto (si no, mostraría "EduTrack Plataforma de…")
        String preencabezado = aTexto(subtitulo != null ? subtitulo : titulo);

        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <meta name="color-scheme" content="light only">
              <title>EduTrack</title>
            </head>
            <body style="margin:0;padding:0;background:%s;font-family:'Segoe UI',Arial,sans-serif;">
              <div style="display:none;max-height:0;overflow:hidden;mso-hide:all;font-size:1px;line-height:1px;color:%s;">%s</div>
              <table role="presentation" width="100%%" cellpadding="0" cellspacing="0" style="background:%s;padding:32px 16px;">
                <tr><td align="center">
                  <table role="presentation" width="100%%" cellpadding="0" cellspacing="0"
                         style="max-width:560px;background:#ffffff;border-radius:12px;border:1px solid %s;overflow:hidden;">
                    <tr>
                      <td bgcolor="%s" style="background-color:%s;padding:28px 40px;text-align:center;">
                        <img src="%s" alt="EduTrack" width="56" height="56"
                             style="border-radius:12px;display:block;margin:0 auto 12px;background:#ffffff;padding:4px;" />
                        <p style="margin:0;font-size:20px;font-weight:800;color:#ffffff;letter-spacing:-0.3px;">EduTrack</p>
                        <p style="margin:4px 0 0;font-size:12px;color:#B9C6E8;letter-spacing:0.5px;">
                          Gestión de prácticas preprofesionales
                        </p>
                        <table role="presentation" align="center" cellpadding="0" cellspacing="0" style="margin:16px auto 0;"><tr>
                          <td width="28" height="4" bgcolor="#ffffff" style="background:#ffffff;font-size:0;line-height:0;">&nbsp;</td>
                          <td width="4" style="font-size:0;line-height:0;">&nbsp;</td>
                          <td width="28" height="4" bgcolor="%s" style="background:%s;font-size:0;line-height:0;">&nbsp;</td>
                          <td width="4" style="font-size:0;line-height:0;">&nbsp;</td>
                          <td width="28" height="4" bgcolor="%s" style="background:%s;font-size:0;line-height:0;">&nbsp;</td>
                        </tr></table>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:32px 40px 28px;">
                        <h1 style="margin:0;font-size:22px;line-height:1.3;font-weight:800;color:%s;">%s</h1>
                        %s
                        <div style="height:1px;background:%s;margin:20px 0;"></div>
                        %s
                        %s
                        %s
                      </td>
                    </tr>
                    <tr>
                      <td style="background:%s;padding:20px 40px;border-top:1px solid %s;">
                        <p style="margin:0 0 4px;font-size:12px;line-height:1.5;color:%s;text-align:center;">
                          %s
                        </p>
                        <p style="margin:12px 0 0;font-size:12px;color:%s;text-align:center;">
                          © %d EduTrack · Todos los derechos reservados
                        </p>
                      </td>
                    </tr>
                  </table>
                </td></tr>
              </table>
            </body>
            </html>
            """.formatted(
                FONDO, FONDO, HtmlUtils.htmlEscape(preencabezado), FONDO, LINEA,
                MARINO, MARINO, logoSrc,
                EMPRESA, EMPRESA, ESTUDIANTE, ESTUDIANTE,
                TEXTO, titulo, subtituloHtml, LINEA,
                contenido, pieTexto != null ? pieTexto : "", alertaHtml,
                SUPERFICIE_2, LINEA, TEXTO_3, PIE_NO_RESPONDER, TEXTO_3, LocalDate.now().getYear()
            );
    }

    /** Escapa texto escrito por usuarios antes de insertarlo en el HTML del correo (evita inyección/phishing). */
    public static String esc(String texto) {
        return texto == null ? "" : HtmlUtils.htmlEscape(texto);
    }

    /**
     * Versión en texto plano de un correo HTML (parte text/plain del mensaje): la leen los clientes sin HTML y
     * los filtros de spam la esperan. Los enlaces quedan como "texto: url"; se ignoran el preencabezado y estilos.
     */
    public static String textoPlano(String html) {
        if (html == null) return "";
        String t = html
            .replaceAll("(?is)<head.*?</head>", "")
            .replaceAll("(?is)<div style=\"display:none[^\"]*\">.*?</div>", "")
            .replaceAll("(?is)<a\\s[^>]*href=['\"]([^'\"]+)['\"][^>]*>(.*?)</a>", "$2: $1")
            .replaceAll("(?i)<br\\s*/?>", "\n")
            .replaceAll("(?i)</(p|div|h1|h2|tr|li)>", "\n")
            .replaceAll("(?i)<li[^>]*>", "- ")
            .replaceAll("<[^>]+>", "");
        t = HtmlUtils.htmlUnescape(t);
        return t.lines().map(String::strip).reduce((a, b) -> a + "\n" + b).orElse("")
                .replaceAll("\n{3,}", "\n\n").strip();
    }

    /** Texto corto de una línea (para el preencabezado): sin etiquetas ni espacios repetidos */
    private static String aTexto(String html) {
        return html == null ? "" : HtmlUtils.htmlUnescape(html.replaceAll("<[^>]+>", "")).replaceAll("\\s+", " ").strip();
    }
}
