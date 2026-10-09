package com.edutrack.shared.service;

import jakarta.mail.MessagingException;
import org.springframework.scheduling.annotation.Async;
import com.edutrack.config.AsyncConfig;
import org.springframework.web.util.HtmlUtils;
import static com.edutrack.shared.service.PlantillaCorreo.esc;
import java.nio.charset.StandardCharsets;
import java.net.URLEncoder;
import org.springframework.beans.factory.annotation.Value;
import jakarta.mail.internet.MimeMessage;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

import java.io.UnsupportedEncodingException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;

@Service
@RequiredArgsConstructor
@Slf4j
// Todos los envíos van en segundo plano (ver AsyncConfig): la petición no espera al servidor SMTP
@Async(AsyncConfig.CORREO_EXECUTOR)
public class EmailService {

    private final JavaMailSender mailSender;
    // Piezas HTML comunes (cabecera, código, alerta, botón): también las usan los correos de incidencia
    private final PlantillaCorreo plantilla;
    // Para reiniciar el conteo de fallos seguidos de un destinatario (incidencias de correos no entregados)
    private final com.edutrack.shared.incidencias.Incidencias incidencias;

    // Remitente configurable (MAIL_FROM); por defecto, la misma cuenta que autentica en el SMTP
    @Value("${app.mail.from}")
    private String remitente;
    private static final String FROM_NAME  = "EduTrack";
    // Base del frontend para los enlaces de los correos (ej. activar cuenta)
    @Value("${app.frontend-url:http://localhost:5173}")
    private String frontendUrl;

    // ══════════════════════════════════════════════════════════════════
    //  MÉTODOS PÚBLICOS — AUTH
    // ══════════════════════════════════════════════════════════════════

    public void enviarVerificacionEmail(String destinatario, String codigo) {
        enviar(destinatario,
               "Activa tu cuenta en EduTrack",
               plantilla.buildEmail(
                   "Activa tu cuenta",
                   "Gracias por unirte a EduTrack. Para completar tu registro, ingresa el código de verificación a continuación.",
                   plantilla.buildCodigo(codigo, "#1a56db", "#eff6ff", "#bfdbfe"),
                   "<p style='margin:0 0 8px;color:#6b7280;font-size:13px;'>⏱ Este código expira en <strong>15 minutos</strong>.</p>" +
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Si no creaste una cuenta en EduTrack, puedes ignorar este mensaje.</p>",
                   null
               ));
    }

    public void enviarCodigo2FA(String destinatario, String codigo) {
        enviar(destinatario,
               "Tu código de acceso — EduTrack",
               plantilla.buildEmail(
                   "Verificación en 2 pasos",
                   "Recibimos una solicitud de inicio de sesión en tu cuenta. Usa el siguiente código para confirmar tu identidad.",
                   plantilla.buildCodigo(codigo, "#16a34a", "#f0fdf4", "#bbf7d0"),
                   "<p style='margin:0 0 8px;color:#6b7280;font-size:13px;'>⏱ Válido por <strong>10 minutos</strong>. No compartas este código con nadie.</p>" +
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Si no intentaste iniciar sesión, te recomendamos cambiar tu contraseña de inmediato.</p>",
                   plantilla.buildAlerta("🔒 Acceso seguro", "Este código es de un solo uso y expira automáticamente.", "#fef3c7", "#f59e0b")
               ));
    }

    public void enviarCodigoVerificacion(String destinatario, String codigo) {
        enviar(destinatario,
               "Código para cambiar tu contraseña — EduTrack",
               plantilla.buildEmail(
                   "Cambio de contraseña",
                   "Recibimos tu solicitud para cambiar la contraseña de tu cuenta. Ingresa el código a continuación para continuar.",
                   plantilla.buildCodigo(codigo, "#000000", "#f5f3ff", "#ddd6fe"),
                   "<p style='margin:0 0 8px;color:#6b7280;font-size:13px;'>⏱ Este código expira en <strong>10 minutos</strong>.</p>" +
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Si no solicitaste este cambio, ignora este correo. Tu contraseña actual seguirá siendo válida.</p>",
                   null
               ));
    }

    public void enviarCodigoRecuperacion(String destinatario, String codigo) {
        enviar(destinatario,
               "Recupera el acceso a tu cuenta — EduTrack",
               plantilla.buildEmail(
                   "Recuperar contraseña",
                   "Recibimos una solicitud para restablecer la contraseña de tu cuenta. Si fuiste tú, usa el siguiente código.",
                   plantilla.buildCodigo(codigo, "#dc2626", "#fef2f2", "#fecaca"),
                   "<p style='margin:0 0 8px;color:#6b7280;font-size:13px;'>⏱ Este código expira en <strong>10 minutos</strong>.</p>" +
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Si no solicitaste esto, alguien más puede haber intentado acceder a tu cuenta. Te recomendamos revisar tu seguridad.</p>",
                   plantilla.buildAlerta("⚠️ Solicitud de restablecimiento", "Si no reconoces esta acción, ignora este correo.", "#fef2f2", "#dc2626")
               ));
    }

    public void enviarBienvenida(String destinatario, String nombre, String rol) {
        String rolLabel = switch (rol) {
            case "ESTUDIANTE"         -> "Estudiante";
            case "EMPRESA"            -> "Empresa";
            case "SUPERVISOR_EMPRESA" -> "Supervisor de prácticas";
            case "COORDINADOR"        -> "Coordinador";
            case "ADMIN_INSTITUCION"  -> "Administrador de la institución";
            case "PLATAFORMA"         -> "Administrador de la plataforma";
            default                   -> "Usuario";
        };

        String[] rolInfo = switch (rol) {
            case "ESTUDIANTE"         -> new String[]{"📚", "Postula a ofertas, registra tus horas, presenta tu plan y bitácora y conversa con tu empresa y tu coordinación desde un solo lugar."};
            case "EMPRESA"            -> new String[]{"🏢", "Publica ofertas, administra a tus practicantes y supervisores, aprueba sus horas y evalúa su desempeño."};
            case "SUPERVISOR_EMPRESA" -> new String[]{"🧭", "Acompaña a los practicantes que te asignaron: revisa sus horas, su plan y su bitácora semanal y evalúalos al final."};
            case "COORDINADOR"        -> new String[]{"🎓", "Aprueba solicitudes, administra convenios, sigue cada práctica y revisa los reportes de tu institución."};
            case "ADMIN_INSTITUCION"  -> new String[]{"🏛️", "Gestiona las cuentas y la configuración de tu institución, además de todas las funciones de coordinación."};
            case "PLATAFORMA"         -> new String[]{"🛠️", "Administra las instituciones que usan EduTrack."};
            default                   -> new String[]{"✨", "Ya puedes acceder a la plataforma y comenzar."};
        };

        String cuerpo = """
            <p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>, bienvenido/a a <strong>EduTrack</strong>.<br>
              Tu cuenta ha sido creada exitosamente como <strong>%s</strong>.
            </p>
            <div style='background:#f8fafc;border-radius:12px;padding:20px 24px;margin-bottom:24px;border-left:4px solid #1a56db;'>
              <p style='margin:0 0 6px;font-size:16px;'>%s <strong style="color:#1a56db;">¿Qué puedes hacer?</strong></p>
              <p style='margin:0;color:#6b7280;font-size:14px;line-height:1.5;'>%s</p>
            </div>
            """.formatted(esc(nombre), rolLabel, rolInfo[0], rolInfo[1]);

        enviar(destinatario,
               "¡Bienvenido/a a EduTrack, " + nombre + "!",
               plantilla.buildEmail(
                   "¡Tu cuenta está lista!",
                   null,
                   cuerpo,
                   plantilla.boton(frontendUrl + "/login", "Ir a EduTrack") +
                   "<p style='margin:16px 0 0;color:#9ca3af;font-size:12px;'>Si no creaste esta cuenta, comunícate con el soporte de EduTrack.</p>",
                   plantilla.buildAlerta("💡 Consejo", "Completa tu perfil para aprovechar al máximo todas las funcionalidades de la plataforma.", "#eff6ff", "#1a56db")
               ));
    }

    public void enviarPasswordCambiado(String destinatario, String nombre) {
        String fecha = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String cuerpo = """
            <p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>, tu contraseña fue actualizada correctamente el <strong>%s</strong>.
            </p>
            """.formatted(esc(nombre), fecha);

        enviar(destinatario,
               "Tu contraseña fue cambiada — EduTrack",
               plantilla.buildEmail(
                   "Contraseña actualizada",
                   null,
                   cuerpo,
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Si no realizaste este cambio, comunícate con soporte de inmediato.</p>",
                   plantilla.buildAlerta("✅ Cambio exitoso", "Tu cuenta está protegida. Recuerda no compartir tu contraseña con nadie.", "#f0fdf4", "#16a34a")
               ));
    }

    public void enviar2FAToggle(String destinatario, String nombre, boolean activado) {
        String estado = activado ? "activada" : "desactivada";
        String emoji  = activado ? "🔒" : "🔓";
        String color  = activado ? "#16a34a" : "#dc2626";
        String fondo  = activado ? "#f0fdf4" : "#fef2f2";

        String cuerpo = """
            <p style='margin:0 0 20px;color:#374151;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>, la verificación en 2 pasos de tu cuenta
              ha sido <strong>%s</strong> exitosamente.
            </p>
            """.formatted(esc(nombre), estado);

        enviar(destinatario,
               "Verificación en 2 pasos " + estado + " — EduTrack",
               plantilla.buildEmail(
                   emoji + " Verificación en 2 pasos " + estado,
                   null,
                   cuerpo,
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Si no realizaste este cambio, cambia tu contraseña de inmediato.</p>",
                   plantilla.buildAlerta(
                       activado ? "✅ Mayor seguridad activada" : "⚠️ Seguridad reducida",
                       activado ? "Ahora recibirás un código en tu correo cada vez que inicies sesión."
                                : "Tu cuenta ya no requiere un código adicional para iniciar sesión.",
                       fondo, color
                   )
               ));
    }

    // ══════════════════════════════════════════════════════════════════
    //  MÉTODOS PÚBLICOS — NOTIFICACIONES
    // ══════════════════════════════════════════════════════════════════

    /** @param motivo motivo del rechazo o la cancelación (lo escribe la empresa o la coordinación; puede ser null) */
    public void enviarNotificacionSolicitud(String destinatario, String nombre,
                                             String estado, String empresa, String motivo) {
        // El nombre de la empresa lo escribe la empresa: se escapa antes de insertarlo en el HTML
        String empresaHtml = esc(empresa);
        String textoEstado = switch (estado) {
            case "APROBADA"   -> "Tu solicitud en <strong>" + empresaHtml + "</strong> ha sido <strong style='color:#16a34a;'>aprobada</strong>. Pronto serás contactado para iniciar.";
            case "RECHAZADA"  -> "Tu solicitud en <strong>" + empresaHtml + "</strong> fue <strong style='color:#dc2626;'>rechazada</strong>. Puedes enviar una nueva solicitud.";
            case "EN_CURSO"   -> "Tu práctica en <strong>" + empresaHtml + "</strong> ha <strong style='color:#1a56db;'>iniciado formalmente</strong>. ¡Mucho éxito!";
            case "FINALIZADA" -> "Tu práctica en <strong>" + empresaHtml + "</strong> ha <strong>finalizado</strong>. Recuerda completar la evaluación.";
            case "CANCELADA"  -> "Tu práctica en <strong>" + empresaHtml + "</strong> fue <strong style='color:#dc2626;'>cancelada</strong> por la coordinación antes de completar las horas requeridas.";
            default           -> "El estado de tu solicitud cambió a: <strong>" + estado + "</strong>.";
        };

        String[] alerta = switch (estado) {
            case "APROBADA"   -> new String[]{"✅ ¡Solicitud aprobada!", "Revisa los detalles en la plataforma y prepárate para iniciar.", "#f0fdf4", "#16a34a"};
            case "RECHAZADA"  -> new String[]{"ℹ️ Solicitud no aprobada", "No te desanimes, puedes postular a otras empresas disponibles.", "#fef2f2", "#dc2626"};
            case "EN_CURSO"   -> new String[]{"🚀 ¡Práctica iniciada!", "Recuerda registrar tus horas semanalmente en EduTrack.", "#eff6ff", "#1a56db"};
            case "FINALIZADA" -> new String[]{"🎓 Práctica finalizada", "Completa la evaluación final para cerrar tu expediente.", "#f5f3ff", "#7c3aed"};
            case "CANCELADA"  -> new String[]{"⛔ Práctica cancelada", "Si tienes dudas, comunícate con tu coordinación para conocer los siguientes pasos.", "#fef2f2", "#dc2626"};
            default           -> new String[]{"📋 Estado actualizado", "Ingresa a EduTrack para más detalles.", "#f8fafc", "#6b7280"};
        };

        // El motivo lo escribe otra persona: se escapa
        String motivoHtml = motivo != null && !motivo.isBlank()
            ? "<p style='margin:12px 0 0;color:#374151;font-size:14px;line-height:1.6;white-space:pre-line;'><strong>Motivo:</strong> "
                  + esc(motivo) + "</p>"
            : "";
        String cuerpo = """
            <p style='margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>,
            </p>
            <p style='margin:0;color:#374151;font-size:15px;line-height:1.6;'>
              %s
            </p>
            %s
            """.formatted(esc(nombre), textoEstado, motivoHtml) + plantilla.boton(frontendUrl + "/login", "Ver mi práctica");

        enviar(destinatario,
               "EduTrack — Tu solicitud fue actualizada",
               plantilla.buildEmail(
                   "Actualización de solicitud",
                   "Tienes una novedad sobre tu práctica preprofesional.",
                   cuerpo,
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Ingresa a EduTrack para ver todos los detalles.</p>",
                   plantilla.buildAlerta(alerta[0], alerta[1], alerta[2], alerta[3])
               ));
    }

    public void enviarHorasCompletas(String destinatario, String nombre) {
        String cuerpo = """
            <p style='margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>,
            </p>
            <p style='margin:0;color:#374151;font-size:15px;line-height:1.6;'>
              ¡Felicitaciones! Has completado las <strong>horas mínimas requeridas</strong>
              para tu práctica preprofesional. Este es un gran logro en tu formación académica.
            </p>
            """.formatted(esc(nombre)) + plantilla.boton(frontendUrl + "/login", "Ver mi avance");

        enviar(destinatario,
               "EduTrack — ¡Horas completadas!",
               plantilla.buildEmail(
                   "¡Horas completadas! 🎉",
                   "Has alcanzado el mínimo de horas requeridas.",
                   cuerpo,
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Ingresa a EduTrack para continuar con el proceso de cierre de tu práctica.</p>",
                   plantilla.buildAlerta("🏆 ¡Gran logro!", "Recuerda completar tu informe final y la evaluación para cerrar tu expediente.", "#f0fdf4", "#16a34a")
               ));
    }

    /**
     * Convenio por vencer (dentro de 30 días) o ya vencido.
     * @param institucion nombre de la institución del convenio (la plataforma es multi-institución)
     * @param paraEmpresa true si el destinatario es la empresa; false si es la coordinación de la institución
     */
    public void enviarAlertaConvenio(String destinatario, String nombreEmpresa, String institucion,
                                      LocalDate fechaFin, boolean vencido, boolean paraEmpresa) {
        String fecha = fechaFin.format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String cuerpo = vencido
            ? """
            <p style='margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;'>
              El convenio de <strong>%s</strong> con <strong>%s</strong> venció el <strong>%s</strong>.
            </p>
            <p style='margin:0;color:#374151;font-size:15px;line-height:1.6;'>
              Para vincular nuevas prácticas con esta empresa es necesario renovarlo.
            </p>
            """.formatted(esc(nombreEmpresa), esc(institucion), fecha)
            : """
            <p style='margin:0 0 16px;color:#374151;font-size:15px;line-height:1.6;'>
              El convenio de <strong>%s</strong> con <strong>%s</strong> vence el <strong>%s</strong>.
            </p>
            <p style='margin:0;color:#374151;font-size:15px;line-height:1.6;'>
              Es necesario iniciar el proceso de renovación para garantizar la continuidad
              de los practicantes activos.
            </p>
            """.formatted(esc(nombreEmpresa), esc(institucion), fecha);
        String pie = paraEmpresa
            ? "Para renovarlo, comunícate con la coordinación de prácticas de " + esc(institucion) + "."
            : "Puedes gestionar la renovación desde Convenios en EduTrack.";

        enviar(destinatario,
               vencido ? "EduTrack — Convenio vencido" : "EduTrack — Convenio próximo a vencer",
               plantilla.buildEmail(
                   vencido ? "⚠️ Convenio vencido" : "⚠️ Convenio por vencer",
                   vencido ? "El convenio ya no está vigente." : "Se requiere acción para renovar el convenio.",
                   cuerpo + (paraEmpresa ? "" : plantilla.boton(frontendUrl + "/login", "Ver convenios")),
                   "<p style='margin:16px 0 0;color:#9ca3af;font-size:12px;'>" + pie + "</p>",
                   vencido ? null
                           : plantilla.buildAlerta("⏰ Acción requerida", "Si no se renueva el convenio, los practicantes activos podrían verse afectados.", "#fef3c7", "#f59e0b")
               ));
    }

    /** @param rolLabel rol en palabras ("coordinador", "supervisor de prácticas"...), lo traduce InvitacionService */
    public void enviarInvitacion(String destinatario, String nombre, String codigo,
                                 String rolLabel, String invitadoPor) {
        String enlace = frontendUrl + "/activar-cuenta?email="
                + URLEncoder.encode(destinatario, StandardCharsets.UTF_8);
        String boton = """
            <div style='text-align:center;margin:8px 0 4px;'>
              <a href='%s' style='display:inline-block;background:#1a56db;color:#ffffff;text-decoration:none;
                                  font-weight:600;font-size:14px;padding:12px 28px;border-radius:10px;'>
                Activar mi cuenta
              </a>
            </div>
            """.formatted(enlace);
        enviar(destinatario,
               "Te invitaron a EduTrack",
               plantilla.buildEmail(
                   "Hola " + esc(nombre) + ", te invitaron a EduTrack",
                   "<strong>" + esc(invitadoPor) + "</strong> te dio acceso como <strong>" + rolLabel
                       + "</strong>. Para activar tu cuenta, usa este código y elige tu contraseña.",
                   plantilla.buildCodigo(codigo, "#1a56db", "#eff6ff", "#bfdbfe") + boton,
                   "<p style='margin:0 0 8px;color:#6b7280;font-size:13px;'>⏱ La invitación expira en <strong>48 horas</strong>.</p>" +
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Si no esperabas esta invitación, puedes ignorar este correo.</p>",
                   null
               ));
    }

    /** Aviso al buzón de la plataforma de un mensaje del formulario de contacto (responder = remitente). */
    /** Confirmación para eliminar la cuenta (derechos ARCO). */
    public void enviarCodigoEliminacion(String destinatario, String nombre, String codigo) {
        enviar(destinatario,
               "Confirma la eliminación de tu cuenta",
               plantilla.buildEmail(
                   "Hola " + esc(nombre) + ", ¿eliminamos tu cuenta?",
                   "Usa este código para confirmar que quieres eliminar tu cuenta de EduTrack.",
                   plantilla.buildCodigo(codigo, "#b91c1c", "#fef2f2", "#fecaca"),
                   "<p style='margin:0 0 8px;color:#6b7280;font-size:13px;'>⏱ El código expira en <strong>15 minutos</strong>.</p>" +
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Si no lo pediste, ignora este correo y cambia tu contraseña.</p>",
                   plantilla.buildAlerta("Esta acción no se puede deshacer",
                       "Se borran tus datos personales, tu CV y tu foto. Los registros de tus prácticas los conserva tu institución de forma anónima.",
                       "#fef2f2", "#dc2626")
               ));
    }

    // ─── Comunicación con el estudiante ───────────────────────────────────

    /** Aviso marcado como importante por coordinación, empresa o supervisor. */
    public void enviarAviso(String destinatario, String nombre, String autor, String titulo,
                            String extracto, String fechaLimite) {
        String limite = fechaLimite != null
            ? plantilla.buildAlerta("Fecha límite: " + esc(fechaLimite), "Revisa el aviso y marca la tarea como hecha cuando la completes.",
                          "#fffbeb", "#d97706")
            : null;
        enviar(destinatario,
               "Aviso importante: " + titulo,
               plantilla.buildEmail(
                   "Hola " + esc(nombre) + ", tienes un aviso importante",
                   "<strong>" + esc(autor) + "</strong> te envió: <strong>" + esc(titulo) + "</strong>",
                   "<p style='margin:0;color:#374151;font-size:14px;line-height:1.6;white-space:pre-line;'>"
                       + esc(extracto) + "</p>" + plantilla.boton(frontendUrl + "/login", "Ver el aviso en EduTrack"),
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Los archivos adjuntos solo se pueden ver dentro de EduTrack.</p>",
                   limite
               ));
    }

    /** Coordinación o la empresa piden un documento por el chat de la práctica. */
    public void enviarSolicitudDocumento(String destinatario, String nombre, String solicitante,
                                         String documento, String nota) {
        String notaHtml = nota != null && !nota.isBlank()
            ? "<p style='margin:12px 0 0;color:#374151;font-size:14px;line-height:1.6;white-space:pre-line;'>"
                  + esc(nota) + "</p>"
            : "";
        enviar(destinatario,
               "Te pidieron un documento: " + documento,
               plantilla.buildEmail(
                   "Hola " + esc(nombre) + ", falta un documento de tu práctica",
                   "<strong>" + esc(solicitante) + "</strong> te pidió: <strong>" + esc(documento) + "</strong>",
                   notaHtml + plantilla.boton(frontendUrl + "/login", "Subir el documento"),
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Puedes subirlo directamente desde el mensaje, en la sección Mensajes.</p>",
                   null
               ));
    }

    /** Resumen de mensajes del chat que llevan un rato sin leerse (no se envía un correo por mensaje). */
    public void enviarMensajesSinLeer(String destinatario, String nombre, int cantidad, String conversacion) {
        String texto = cantidad == 1 ? "un mensaje nuevo" : cantidad + " mensajes nuevos";
        enviar(destinatario,
               "Tienes " + texto + " en EduTrack",
               plantilla.buildEmail(
                   "Hola " + esc(nombre) + ", tienes " + texto,
                   "En tu conversación con <strong>" + esc(conversacion) + "</strong>.",
                   plantilla.boton(frontendUrl + "/login", "Leer en EduTrack"),
                   "<p style='margin:0;color:#9ca3af;font-size:12px;'>Te avisamos cuando un mensaje lleva más de 30 minutos sin leerse.</p>",
                   null
               ));
    }

    public void enviarMensajeContacto(String buzon, String nombre, String email, String asunto, String mensaje) {
        // Todo lo escrito por el visitante se escapa: es texto de cualquiera de internet dentro de HTML
        String cuerpo = """
            <p style='margin:0 0 6px;color:#6b7280;font-size:13px;'><strong>De:</strong> %s &lt;%s&gt;</p>
            <p style='margin:0 0 16px;color:#6b7280;font-size:13px;'><strong>Asunto:</strong> %s</p>
            <div style='background:#f8fafc;border:1px solid #e2e8f0;border-radius:10px;padding:16px;
                        color:#374151;font-size:14px;line-height:1.6;white-space:pre-wrap;'>%s</div>
            """.formatted(HtmlUtils.htmlEscape(nombre), HtmlUtils.htmlEscape(email),
                          HtmlUtils.htmlEscape(asunto), HtmlUtils.htmlEscape(mensaje));
        String html = plantilla.buildEmail("Nuevo mensaje de contacto", "Responde a este correo para contestar directamente.",
                                 cuerpo, null, null)
                .replace(PlantillaCorreo.PIE_NO_RESPONDER, "Este correo fue enviado desde el formulario de contacto de EduTrack.<br>\n"
                        + "                          Al responder, tu respuesta le llegará directamente al remitente.");
        enviar(buzon, "Contacto web: " + asunto, html, email);
    }

    private void enviar(String destinatario, String asunto, String html) {
        enviar(destinatario, asunto, html, null);
    }

    private void enviar(String destinatario, String asunto, String html, String responderA) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, "UTF-8");
            helper.setFrom(remitente, FROM_NAME);
            helper.setTo(destinatario);
            helper.setSubject(asunto);
            helper.setText(html, true);
            if (responderA != null) helper.setReplyTo(responderA);
            mailSender.send(message);
            log.info("Email '{}' enviado a {}", asunto, enmascarar(destinatario));
            incidencias.correoEntregado(destinatario);
        } catch (MessagingException | UnsupportedEncodingException e) {
            log.error("Error enviando email a {}: {}", enmascarar(destinatario), e.getMessage());
            throw new RuntimeException("No se pudo enviar el correo");
        }
    }

    /** Para los logs: a***@dominio.com (el email completo es un dato personal). */
    private static String enmascarar(String email) {
        int arroba = email == null ? -1 : email.indexOf('@');
        return arroba <= 0 ? "***" : email.charAt(0) + "***" + email.substring(arroba);
    }
}
