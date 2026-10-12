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
                   plantilla.buildCodigo(codigo),
                   "<p style='margin:0 0 8px;color:#4A5468;font-size:13px;'>Este código expira en <strong>15 minutos</strong>.</p>" +
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Si no creaste una cuenta en EduTrack, puedes ignorar este mensaje.</p>",
                   null
               ));
    }

    public void enviarCodigo2FA(String destinatario, String codigo) {
        enviar(destinatario,
               "Tu código de acceso — EduTrack",
               plantilla.buildEmail(
                   "Verificación en 2 pasos",
                   "Recibimos una solicitud de inicio de sesión en tu cuenta. Usa el siguiente código para confirmar tu identidad.",
                   plantilla.buildCodigo(codigo),
                   "<p style='margin:0 0 8px;color:#4A5468;font-size:13px;'>Válido por <strong>10 minutos</strong>. No compartas este código con nadie.</p>" +
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Si no intentaste iniciar sesión, te recomendamos cambiar tu contraseña de inmediato.</p>",
                   plantilla.buildAlerta("Acceso seguro", "Este código es de un solo uso y expira automáticamente.",PlantillaCorreo.Tono.PENDIENTE)
               ));
    }

    public void enviarCodigoVerificacion(String destinatario, String codigo) {
        enviar(destinatario,
               "Código para cambiar tu contraseña — EduTrack",
               plantilla.buildEmail(
                   "Cambio de contraseña",
                   "Recibimos tu solicitud para cambiar la contraseña de tu cuenta. Ingresa el código a continuación para continuar.",
                   plantilla.buildCodigo(codigo),
                   "<p style='margin:0 0 8px;color:#4A5468;font-size:13px;'>Este código expira en <strong>10 minutos</strong>.</p>" +
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Si no solicitaste este cambio, ignora este correo. Tu contraseña actual seguirá siendo válida.</p>",
                   null
               ));
    }

    public void enviarCodigoRecuperacion(String destinatario, String codigo) {
        enviar(destinatario,
               "Recupera el acceso a tu cuenta — EduTrack",
               plantilla.buildEmail(
                   "Recuperar contraseña",
                   "Recibimos una solicitud para restablecer la contraseña de tu cuenta. Si fuiste tú, usa el siguiente código.",
                   plantilla.buildCodigo(codigo),
                   "<p style='margin:0 0 8px;color:#4A5468;font-size:13px;'>Este código expira en <strong>10 minutos</strong>.</p>" +
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Si no solicitaste esto, alguien más puede haber intentado acceder a tu cuenta. Te recomendamos revisar tu seguridad.</p>",
                   plantilla.buildAlerta("Solicitud de restablecimiento", "Si no reconoces esta acción, ignora este correo.",PlantillaCorreo.Tono.PELIGRO)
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
            case "ESTUDIANTE"         -> new String[]{"", "Postula a ofertas, registra tus horas, presenta tu plan y bitácora y conversa con tu empresa y tu coordinación desde un solo lugar."};
            case "EMPRESA"            -> new String[]{"", "Publica ofertas, administra a tus practicantes y supervisores, aprueba sus horas y evalúa su desempeño."};
            case "SUPERVISOR_EMPRESA" -> new String[]{"", "Acompaña a los practicantes que te asignaron: revisa sus horas, su plan y su bitácora semanal y evalúalos al final."};
            case "COORDINADOR"        -> new String[]{"", "Aprueba solicitudes, administra convenios, sigue cada práctica y revisa los reportes de tu institución."};
            case "ADMIN_INSTITUCION"  -> new String[]{"", "Gestiona las cuentas y la configuración de tu institución, además de todas las funciones de coordinación."};
            case "PLATAFORMA"         -> new String[]{"", "Administra las instituciones que usan EduTrack."};
            default                   -> new String[]{"", "Ya puedes acceder a la plataforma y comenzar."};
        };

        String cuerpo = """
            <p style='margin:0 0 20px;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>, bienvenido/a a <strong>EduTrack</strong>.<br>
              Tu cuenta ha sido creada exitosamente como <strong>%s</strong>.
            </p>
            <div style='background:#F7F9FF;border-radius:12px;padding:20px 24px;margin-bottom:24px;'>
              <p style='margin:0 0 6px;font-size:16px;'><strong style="color:#011961;">¿Qué puedes hacer?</strong></p>
              <p style='margin:0;color:#4A5468;font-size:14px;line-height:1.5;'>%s</p>
            </div>
            """.formatted(esc(nombre), rolLabel, rolInfo[1]);

        enviar(destinatario,
               "¡Bienvenido/a a EduTrack, " + nombre + "!",
               plantilla.buildEmail(
                   "¡Tu cuenta está lista!",
                   null,
                   cuerpo,
                   plantilla.boton(frontendUrl + "/login", "Ir a EduTrack") +
                   "<p style='margin:16px 0 0;color:#5F6B80;font-size:12px;'>Si no creaste esta cuenta, comunícate con el soporte de EduTrack.</p>",
                   plantilla.buildAlerta("Consejo", "Completa tu perfil para aprovechar al máximo todas las funcionalidades de la plataforma.",PlantillaCorreo.Tono.INFO)
               ));
    }

    public void enviarPasswordCambiado(String destinatario, String nombre) {
        String fecha = LocalDate.now().format(DateTimeFormatter.ofPattern("dd/MM/yyyy"));
        String cuerpo = """
            <p style='margin:0 0 20px;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>, tu contraseña fue actualizada correctamente el <strong>%s</strong>.
            </p>
            """.formatted(esc(nombre), fecha);

        enviar(destinatario,
               "Tu contraseña fue cambiada — EduTrack",
               plantilla.buildEmail(
                   "Contraseña actualizada",
                   null,
                   cuerpo,
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Si no realizaste este cambio, comunícate con soporte de inmediato.</p>",
                   plantilla.buildAlerta("Cambio exitoso", "Tu cuenta está protegida. Recuerda no compartir tu contraseña con nadie.",PlantillaCorreo.Tono.OK)
               ));
    }

    public void enviar2FAToggle(String destinatario, String nombre, boolean activado) {
        String estado = activado ? "activada" : "desactivada";

        String cuerpo = """
            <p style='margin:0 0 20px;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>, la verificación en 2 pasos de tu cuenta
              ha sido <strong>%s</strong> exitosamente.
            </p>
            """.formatted(esc(nombre), estado);

        enviar(destinatario,
               "Verificación en 2 pasos " + estado + " — EduTrack",
               plantilla.buildEmail(
                   "Verificación en 2 pasos " + estado,
                   null,
                   cuerpo,
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Si no realizaste este cambio, cambia tu contraseña de inmediato.</p>",
                   plantilla.buildAlerta(
                       activado ? "Mayor seguridad activada" : "Seguridad reducida",
                       activado ? "Ahora recibirás un código en tu correo cada vez que inicies sesión."
                                : "Tu cuenta ya no requiere un código adicional para iniciar sesión.",
                       activado ? PlantillaCorreo.Tono.OK : PlantillaCorreo.Tono.PELIGRO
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
            case "APROBADA"   -> "Tu solicitud en <strong>" + empresaHtml + "</strong> ha sido <strong style='color:#12704A;'>aprobada</strong>. Pronto serás contactado para iniciar.";
            case "RECHAZADA"  -> "Tu solicitud en <strong>" + empresaHtml + "</strong> fue <strong style='color:#B42318;'>rechazada</strong>. Puedes enviar una nueva solicitud.";
            case "EN_CURSO"   -> "Tu práctica en <strong>" + empresaHtml + "</strong> ha <strong style='color:#0053F4;'>iniciado formalmente</strong>. ¡Mucho éxito!";
            case "FINALIZADA" -> "Tu práctica en <strong>" + empresaHtml + "</strong> ha <strong>finalizado</strong>. Recuerda completar la evaluación.";
            case "CANCELADA"  -> "Tu práctica en <strong>" + empresaHtml + "</strong> fue <strong style='color:#B42318;'>cancelada</strong> por la coordinación antes de completar las horas requeridas.";
            default           -> "El estado de tu solicitud cambió a: <strong>" + estado + "</strong>.";
        };

        String[] alerta = switch (estado) {
            case "APROBADA"   -> new String[]{"¡Solicitud aprobada!", "Revisa los detalles en la plataforma y prepárate para iniciar.", "OK"};
            case "RECHAZADA"  -> new String[]{"Solicitud no aprobada", "No te desanimes, puedes postular a otras empresas disponibles.", "PELIGRO"};
            case "EN_CURSO"   -> new String[]{"¡Práctica iniciada!", "Recuerda registrar tus horas semanalmente en EduTrack.", "INFO"};
            case "FINALIZADA" -> new String[]{"Práctica finalizada", "Completa la evaluación final para cerrar tu expediente.", "INFO"};
            case "CANCELADA"  -> new String[]{"Práctica cancelada", "Si tienes dudas, comunícate con tu coordinación para conocer los siguientes pasos.", "PELIGRO"};
            default           -> new String[]{"Estado actualizado", "Ingresa a EduTrack para más detalles.", "INFO"};
        };

        // El motivo lo escribe otra persona: se escapa
        String motivoHtml = motivo != null && !motivo.isBlank()
            ? "<p style='margin:12px 0 0;color:#1A1F2E;font-size:14px;line-height:1.6;white-space:pre-line;'><strong>Motivo:</strong> "
                  + esc(motivo) + "</p>"
            : "";
        String cuerpo = """
            <p style='margin:0 0 16px;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>,
            </p>
            <p style='margin:0;color:#1A1F2E;font-size:15px;line-height:1.6;'>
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
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Ingresa a EduTrack para ver todos los detalles.</p>",
                   plantilla.buildAlerta(alerta[0], alerta[1], PlantillaCorreo.Tono.valueOf(alerta[2]))
               ));
    }

    public void enviarHorasCompletas(String destinatario, String nombre) {
        String cuerpo = """
            <p style='margin:0 0 16px;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              Hola <strong>%s</strong>,
            </p>
            <p style='margin:0;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              ¡Felicitaciones! Has completado las <strong>horas mínimas requeridas</strong>
              para tu práctica preprofesional. Este es un gran logro en tu formación académica.
            </p>
            """.formatted(esc(nombre)) + plantilla.boton(frontendUrl + "/login", "Ver mi avance");

        enviar(destinatario,
               "EduTrack — ¡Horas completadas!",
               plantilla.buildEmail(
                   "¡Horas completadas! ",
                   "Has alcanzado el mínimo de horas requeridas.",
                   cuerpo,
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Ingresa a EduTrack para continuar con el proceso de cierre de tu práctica.</p>",
                   plantilla.buildAlerta("¡Gran logro!", "Recuerda completar tu informe final y la evaluación para cerrar tu expediente.",PlantillaCorreo.Tono.OK)
               ));
    }

    /** A la empresa o al supervisor: el practicante completó las horas y su práctica ya se puede finalizar. Los enlaces son rutas del frontend ("/empresa/practicantes?solicitud=3"). */
    public void enviarPracticaListaParaFinalizar(String destinatario, String nombre, String estudiante,
                                                 int horasAprobadas, int horasRequeridas, String enlace) {
        String cuerpo = PlantillaCorreo.parrafo("Hola <strong>" + esc(nombre) + "</strong>,")
            + PlantillaCorreo.parrafo("<strong>" + esc(estudiante) + "</strong> completó las horas de su práctica: <strong>"
                + horasAprobadas + " de " + horasRequeridas + " horas aprobadas</strong>. Ya puedes finalizarla.")
            + plantilla.boton(frontendUrl + enlace, "Finalizar la práctica");
        enviar(destinatario,
               "Práctica lista para finalizar: " + estudiante,
               plantilla.buildEmail(
                   "Práctica lista para finalizar",
                   esc(estudiante) + " completó sus horas.",
                   cuerpo,
                   PlantillaCorreo.nota("Al finalizarla se emite su constancia y se habilitan las evaluaciones. "
                       + "Basta con que la finalice una persona: la empresa o el supervisor asignado."),
                   null
               ));
    }

    /**
     * Al estudiante: su práctica fue finalizada. Detalla quién la cerró, el periodo, las horas y la nota del
     * encargado (opcional), con enlaces a la constancia y a la evaluación de la empresa.
     */
    public void enviarPracticaFinalizada(String destinatario, String nombre, String finalizadaPor, String rolFinalizador,
                                         String empresa, LocalDate inicio, LocalDate fin, LocalDate cierre,
                                         int horasAprobadas, String nota, String enlaceConstancia, String enlaceEvaluar) {
        DateTimeFormatter f = DateTimeFormatter.ofPattern("dd/MM/yyyy");
        String fila = "<tr><td style='padding:6px 0;color:" + PlantillaCorreo.TEXTO_3 + ";font-size:13px;width:42%%;'>%s</td>"
                    + "<td style='padding:6px 0;color:" + PlantillaCorreo.TEXTO + ";font-size:14px;font-weight:600;'>%s</td></tr>";
        String datos = "<table role='presentation' width='100%' cellpadding='0' cellspacing='0' style='margin:4px 0 8px;'>"
            + fila.formatted("Finalizada por", esc(finalizadaPor) + " · " + esc(rolFinalizador))
            + fila.formatted("Fecha de cierre", cierre.format(f))
            + fila.formatted("Empresa", esc(empresa))
            + fila.formatted("Periodo", inicio.format(f) + " al " + fin.format(f))
            + fila.formatted("Horas aprobadas", String.valueOf(horasAprobadas))
            + "</table>";
        String notaHtml = nota != null && !nota.isBlank()
            ? "<div style='background:" + PlantillaCorreo.SUPERFICIE_2 + ";border-radius:8px;padding:14px 18px;margin:16px 0 0;'>"
                + "<p style='margin:0 0 4px;font-size:12px;font-weight:700;letter-spacing:1px;text-transform:uppercase;color:"
                + PlantillaCorreo.TEXTO_3 + ";'>Mensaje de " + esc(finalizadaPor) + "</p>"
                + "<p style='margin:0;font-size:14px;line-height:1.6;color:" + PlantillaCorreo.TEXTO + ";white-space:pre-line;'>"
                + esc(nota) + "</p></div>"
            : "";
        String cuerpo = PlantillaCorreo.parrafo("Hola <strong>" + esc(nombre) + "</strong>, tu práctica en <strong>"
                + esc(empresa) + "</strong> fue finalizada.")
            + datos + notaHtml
            + plantilla.boton(frontendUrl + enlaceConstancia, "Descargar mi constancia")
            + "<p style='margin:12px 0 0;text-align:center;font-size:14px;'><a href='" + frontendUrl + enlaceEvaluar
            + "' style='color:" + PlantillaCorreo.PRIMARIO + ";font-weight:600;'>Evaluar a la empresa</a></p>";
        enviar(destinatario,
               "Tu práctica fue finalizada — EduTrack",
               plantilla.buildEmail(
                   "Tu práctica fue finalizada",
                   esc(finalizadaPor) + " cerró tu práctica en " + esc(empresa) + ". Tu constancia ya está lista.",
                   cuerpo,
                   PlantillaCorreo.nota("La constancia tiene un código QR para que cualquiera pueda verificarla. "
                       + "Tu evaluación de la empresa ayuda a tu institución a decidir qué convenios renovar."),
                   null
               ));
    }

    /** Recordatorio de evaluación pendiente (estudiante → empresa o empresa → estudiante) a los días del cierre. */
    public void enviarRecordatorioEvaluacion(String destinatario, String nombre, String evaluado, int dias, String enlace) {
        enviar(destinatario,
               "Recordatorio: evalúa a " + evaluado,
               plantilla.buildEmail(
                   "Tienes una evaluación pendiente",
                   "La práctica terminó hace " + dias + " días y aún falta tu evaluación de " + esc(evaluado) + ".",
                   PlantillaCorreo.parrafo("Hola <strong>" + esc(nombre) + "</strong>, toma menos de dos minutos: "
                       + "cinco criterios de 1 a 5 y un comentario opcional.")
                       + plantilla.boton(frontendUrl + enlace, "Evaluar ahora"),
                   null,
                   null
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
            <p style='margin:0 0 16px;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              El convenio de <strong>%s</strong> con <strong>%s</strong> venció el <strong>%s</strong>.
            </p>
            <p style='margin:0;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              Para vincular nuevas prácticas con esta empresa es necesario renovarlo.
            </p>
            """.formatted(esc(nombreEmpresa), esc(institucion), fecha)
            : """
            <p style='margin:0 0 16px;color:#1A1F2E;font-size:15px;line-height:1.6;'>
              El convenio de <strong>%s</strong> con <strong>%s</strong> vence el <strong>%s</strong>.
            </p>
            <p style='margin:0;color:#1A1F2E;font-size:15px;line-height:1.6;'>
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
                   vencido ? "Convenio vencido" : "Convenio por vencer",
                   vencido ? "El convenio ya no está vigente." : "Se requiere acción para renovar el convenio.",
                   cuerpo + (paraEmpresa ? "" : plantilla.boton(frontendUrl + "/login", "Ver convenios")),
                   "<p style='margin:16px 0 0;color:#5F6B80;font-size:12px;'>" + pie + "</p>",
                   vencido ? null
                           : plantilla.buildAlerta("Acción requerida", "Si no se renueva el convenio, los practicantes activos podrían verse afectados.",PlantillaCorreo.Tono.PENDIENTE)
               ));
    }

    /** @param rolLabel rol en palabras ("coordinador", "supervisor de prácticas"...), lo traduce InvitacionService */
    public void enviarInvitacion(String destinatario, String nombre, String codigo,
                                 String rolLabel, String invitadoPor) {
        String enlace = frontendUrl + "/activar-cuenta?email="
                + URLEncoder.encode(destinatario, StandardCharsets.UTF_8);
        String boton = """
            <div style='text-align:center;margin:8px 0 4px;'>
              <a href='%s' style='display:inline-block;background:#0053F4;color:#ffffff;text-decoration:none;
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
                   plantilla.buildCodigo(codigo) + boton,
                   "<p style='margin:0 0 8px;color:#4A5468;font-size:13px;'>La invitación expira en <strong>48 horas</strong>.</p>" +
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Si no esperabas esta invitación, puedes ignorar este correo.</p>",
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
                   plantilla.buildCodigo(codigo),
                   "<p style='margin:0 0 8px;color:#4A5468;font-size:13px;'>El código expira en <strong>15 minutos</strong>.</p>" +
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Si no lo pediste, ignora este correo y cambia tu contraseña.</p>",
                   plantilla.buildAlerta("Esta acción no se puede deshacer",
                       "Se borran tus datos personales, tu CV y tu foto. Los registros de tus prácticas los conserva tu institución de forma anónima.",PlantillaCorreo.Tono.PELIGRO)
               ));
    }

    // ─── Comunicación con el estudiante ───────────────────────────────────

    /** Aviso marcado como importante por coordinación, empresa o supervisor. */
    public void enviarAviso(String destinatario, String nombre, String autor, String titulo,
                            String extracto, String fechaLimite) {
        String limite = fechaLimite != null
            ? plantilla.buildAlerta("Fecha límite: " + esc(fechaLimite), "Revisa el aviso y marca la tarea como hecha cuando la completes.",PlantillaCorreo.Tono.PENDIENTE)
            : null;
        enviar(destinatario,
               "Aviso importante: " + titulo,
               plantilla.buildEmail(
                   "Hola " + esc(nombre) + ", tienes un aviso importante",
                   "<strong>" + esc(autor) + "</strong> te envió: <strong>" + esc(titulo) + "</strong>",
                   "<p style='margin:0;color:#1A1F2E;font-size:14px;line-height:1.6;white-space:pre-line;'>"
                       + esc(extracto) + "</p>" + plantilla.boton(frontendUrl + "/login", "Ver el aviso en EduTrack"),
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Los archivos adjuntos solo se pueden ver dentro de EduTrack.</p>",
                   limite
               ));
    }

    /** Coordinación o la empresa piden un documento por el chat de la práctica. */
    public void enviarSolicitudDocumento(String destinatario, String nombre, String solicitante,
                                         String documento, String nota) {
        String notaHtml = nota != null && !nota.isBlank()
            ? "<p style='margin:12px 0 0;color:#1A1F2E;font-size:14px;line-height:1.6;white-space:pre-line;'>"
                  + esc(nota) + "</p>"
            : "";
        enviar(destinatario,
               "Te pidieron un documento: " + documento,
               plantilla.buildEmail(
                   "Hola " + esc(nombre) + ", falta un documento de tu práctica",
                   "<strong>" + esc(solicitante) + "</strong> te pidió: <strong>" + esc(documento) + "</strong>",
                   notaHtml + plantilla.boton(frontendUrl + "/login", "Subir el documento"),
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Puedes subirlo directamente desde el mensaje, en la sección Mensajes.</p>",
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
                   "<p style='margin:0;color:#5F6B80;font-size:12px;'>Te avisamos cuando un mensaje lleva más de 30 minutos sin leerse.</p>",
                   null
               ));
    }

    public void enviarMensajeContacto(String buzon, String nombre, String email, String asunto, String mensaje) {
        // Todo lo escrito por el visitante se escapa: es texto de cualquiera de internet dentro de HTML
        String cuerpo = """
            <p style='margin:0 0 6px;color:#4A5468;font-size:13px;'><strong>De:</strong> %s &lt;%s&gt;</p>
            <p style='margin:0 0 16px;color:#4A5468;font-size:13px;'><strong>Asunto:</strong> %s</p>
            <div style='background:#F7F9FF;border:1px solid #DDE3EC;border-radius:10px;padding:16px;
                        color:#1A1F2E;font-size:14px;line-height:1.6;white-space:pre-wrap;'>%s</div>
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
            // Texto plano y HTML (multipart/alternative): clientes sin HTML y filtros de spam leen el texto
            helper.setText(PlantillaCorreo.textoPlano(html), html);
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
