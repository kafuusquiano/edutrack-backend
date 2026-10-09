package com.edutrack.shared.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.util.HtmlUtils;

import java.time.LocalDate;

/**
 * Piezas HTML de los correos de EduTrack (cabecera con logo, caja de código, alerta, botón y pie).
 * Sin estado ni envío: la usan EmailService (envío en segundo plano) y los correos de incidencia (que necesitan
 * saber si el envío funcionó). Los estilos van en línea porque así lo exigen los clientes de correo.
 */
@Component
public class PlantillaCorreo {

    public static final String PIE_NO_RESPONDER =
            "Este correo fue enviado automáticamente por EduTrack.<br>\n                          Por favor no respondas a este mensaje.";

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
            <div style='background:#f8fafc;border:1.5px solid #e2e8f0;border-radius:16px;
                        padding:20px 24px;text-align:center;margin:24px 0;'>
              <p style='margin:0 0 6px;font-size:12px;font-weight:600;
                         color:#475569;letter-spacing:1px;text-transform:uppercase;'>%s</p>
              <span style='font-size:22px;font-weight:800;letter-spacing:2px;color:#0f172a;
                           font-family:monospace;word-break:break-all;'>%s</span>
              <p style='margin:8px 0 0;font-size:13px;color:#475569;'>%s</p>
            </div>
            """.formatted(etiqueta, valor, nota);
    }


    public String boton(String enlace, String texto) {
        return """
            <div style='text-align:center;margin:20px 0 4px;'>
              <a href='%s' style='display:inline-block;background:#1a56db;color:#ffffff;text-decoration:none;
                                  font-weight:600;font-size:14px;padding:12px 28px;border-radius:10px;'>%s</a>
            </div>
            """.formatted(enlace, texto);
    }

    // ══════════════════════════════════════════════════════════════════
    //  CONSTRUCTORES INTERNOS
    // ══════════════════════════════════════════════════════════════════

    public String buildCodigo(String codigo, String colorTexto, String colorFondo, String colorBorde) {
        return """
            <div style='background:%s;border:1.5px solid %s;border-radius:16px;
                        padding:28px 24px;text-align:center;margin:24px 0;'>
              <p style='margin:0 0 8px;font-size:12px;font-weight:600;
                         color:%s;letter-spacing:1px;text-transform:uppercase;'>
                Código de verificación
              </p>
              <span style='font-size:44px;font-weight:800;letter-spacing:14px;
                           color:%s;font-family:monospace;'>
                %s
              </span>
            </div>
            """.formatted(colorFondo, colorBorde, colorTexto, colorTexto, codigo);
    }



    public String buildAlerta(String titulo, String mensaje, String fondo, String color) {
        return """
            <div style='background:%s;border-radius:10px;padding:14px 18px;margin-top:20px;
                        border-left:3px solid %s;'>
              <p style='margin:0 0 4px;font-size:13px;font-weight:600;color:%s;'>%s</p>
              <p style='margin:0;font-size:12px;color:#6b7280;line-height:1.5;'>%s</p>
            </div>
            """.formatted(fondo, color, color, titulo, mensaje);
    }


    public String buildEmail(String titulo, String subtitulo,
                               String contenido, String pieTexto, String alertaExtra) {
        String subtituloHtml = subtitulo != null
            ? "<p style='margin:8px 0 0;color:#6b7280;font-size:14px;line-height:1.5;'>" + subtitulo + "</p>"
            : "";
        String alertaHtml = alertaExtra != null ? alertaExtra : "";

        return """
            <!DOCTYPE html>
            <html lang="es">
            <head>
              <meta charset="UTF-8">
              <meta name="viewport" content="width=device-width, initial-scale=1.0">
              <title>EduTrack</title>
            </head>
            <body style="margin:0;padding:0;background:#f1f5f9;font-family:'Segoe UI',Arial,sans-serif;">
              <table width="100%%" cellpadding="0" cellspacing="0" style="background:#f1f5f9;padding:32px 16px;">
                <tr><td align="center">
                  <table width="100%%" cellpadding="0" cellspacing="0"
                         style="max-width:560px;background:#ffffff;border-radius:20px;
                                box-shadow:0 4px 24px rgba(0,0,0,0.08);overflow:hidden;">
                    <tr>
                      <td bgcolor="#1a56db"
                          style="background-color:#1a56db;background:linear-gradient(135deg,#1a56db 0%%,#1e40af 100%%);
                                 padding:32px 40px;text-align:center;">
                        <img src="%s" alt="EduTrack" width="72" height="72"
                             style="border-radius:16px;display:block;margin:0 auto 16px;
                                    background:#fff;padding:4px;" />
                        <h1 style="margin:0;font-size:22px;font-weight:700;color:#ffffff;letter-spacing:-0.3px;">
                          EduTrack
                        </h1>
                        <p style="margin:4px 0 0;font-size:12px;color:rgba(255,255,255,0.7);letter-spacing:0.5px;">
                          Plataforma de Gestión de Prácticas Preprofesionales
                        </p>
                      </td>
                    </tr>
                    <tr>
                      <td style="padding:36px 40px 28px;">
                        <h2 style="margin:0 0 8px;font-size:20px;font-weight:700;color:#111827;">%s</h2>
                        %s
                        <div style="height:1px;background:#f3f4f6;margin:20px 0;"></div>
                        %s
                        %s
                        %s
                      </td>
                    </tr>
                    <tr>
                      <td style="background:#f8fafc;padding:20px 40px;border-top:1px solid #e5e7eb;">
                        <p style="margin:0 0 4px;font-size:12px;color:#9ca3af;text-align:center;">
                          %s
                        </p>
                        <p style="margin:12px 0 0;font-size:11px;color:#d1d5db;text-align:center;">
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
                logoSrc, titulo, subtituloHtml,
                contenido, pieTexto != null ? pieTexto : "", alertaHtml,
                PIE_NO_RESPONDER, LocalDate.now().getYear()
            );
    }

    /** Escapa texto escrito por usuarios antes de insertarlo en el HTML del correo (evita inyección/phishing). */
    public static String esc(String texto) {
        return texto == null ? "" : HtmlUtils.htmlEscape(texto);
    }
}
