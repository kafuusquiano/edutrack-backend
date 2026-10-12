package com.edutrack.correos;

import com.edutrack.shared.service.EmailService;
import jakarta.mail.BodyPart;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import org.springframework.test.util.ReflectionTestUtils;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Genera todos los correos con datos de ejemplo (sin enviarlos ni modificar EmailService) y los guarda en
 * target/correos/*.html para revisarlos en el navegador. Además comprueba que el texto escrito por usuarios
 * se escape en el HTML: un nombre o asunto con etiquetas no puede inyectar contenido en el correo.
 */
class VistaPreviaCorreosTest {

    /** Texto malicioso típico: si aparece sin escapar, el correo permitiría inyectar HTML/enlaces */
    private static final String INYECCION = "<a href='http://phishing.test'>clic</a>";
    private static final Map<String, String[]> correos = new LinkedHashMap<>();
    static final String LOGO = "https://res.cloudinary.com/myvnwjeu/image/upload/w_144,h_144,c_pad,f_png,q_auto/v1788588676/logo-edutrack.png";  // archivo -> {asunto, html}

    @BeforeAll
    static void generar() throws Exception {
        String[] actual = new String[1];
        JavaMailSenderImpl capturador = new JavaMailSenderImpl() {
            @Override
            public void send(MimeMessage mensaje) {
                try {
                    mensaje.saveChanges();  // fija los Content-Type de cada parte
                    correos.put(actual[0], new String[]{mensaje.getSubject(), html(mensaje), texto(mensaje)});
                } catch (Exception e) {
                    throw new IllegalStateException(e);
                }
            }
        };
        com.edutrack.shared.service.PlantillaCorreo plantilla = new com.edutrack.shared.service.PlantillaCorreo();
        ReflectionTestUtils.setField(plantilla, "logoSrc", LOGO);
        EmailService email = new EmailService(capturador, plantilla,
                new com.edutrack.shared.incidencias.Incidencias(evento -> { }));
        ReflectionTestUtils.setField(email, "remitente", "no-responder@edutrack.test");
        ReflectionTestUtils.setField(email, "frontendUrl", "https://app.edutrack.test");

        Map<String, Runnable> casos = new LinkedHashMap<>();
        casos.put("01-verificacion-email", () -> email.enviarVerificacionEmail("ana@test.com", "482913"));
        casos.put("02-codigo-2fa", () -> email.enviarCodigo2FA("ana@test.com", "730155"));
        casos.put("03-codigo-cambio-password", () -> email.enviarCodigoVerificacion("ana@test.com", "118274"));
        casos.put("04-recuperacion", () -> email.enviarCodigoRecuperacion("ana@test.com", "905531"));
        casos.put("05-bienvenida-estudiante", () -> email.enviarBienvenida("ana@test.com", "Ana García " + INYECCION, "ESTUDIANTE"));
        casos.put("05b-bienvenida-supervisor", () -> email.enviarBienvenida("sup@test.com", "Luis Paredes", "SUPERVISOR_EMPRESA"));
        casos.put("06-password-cambiado", () -> email.enviarPasswordCambiado("ana@test.com", "Ana García"));
        casos.put("07-2fa-activada", () -> email.enviar2FAToggle("ana@test.com", "Ana García", true));
        casos.put("08-solicitud-aprobada", () -> email.enviarNotificacionSolicitud("ana@test.com", "Ana García", "APROBADA", "Tech " + INYECCION, null));
        casos.put("09-solicitud-cancelada", () -> email.enviarNotificacionSolicitud("ana@test.com", "Ana García", "CANCELADA", "Tech Solutions SAC",
                "No asistió durante tres semanas " + INYECCION));
        casos.put("10-horas-completas", () -> email.enviarHorasCompletas("ana@test.com", "Ana García"));
        casos.put("11-convenio-por-vencer-empresa", () -> email.enviarAlertaConvenio("empresa@test.com", "Tech " + INYECCION,
                "Universidad Prueba " + INYECCION, java.time.LocalDate.of(2026, 11, 30), false, true));
        casos.put("11b-convenio-por-vencer-coordinacion", () -> email.enviarAlertaConvenio("coord@test.com", "Tech Solutions SAC",
                "Universidad Prueba", java.time.LocalDate.of(2026, 11, 30), false, false));
        casos.put("11c-convenio-vencido-coordinacion", () -> email.enviarAlertaConvenio("coord@test.com", "Tech Solutions SAC",
                "Universidad Prueba", java.time.LocalDate.of(2026, 9, 30), true, false));
        casos.put("12-invitacion", () -> email.enviarInvitacion("sup@test.com", "Luis " + INYECCION, "551203", "supervisor de prácticas", "Tech " + INYECCION));
        casos.put("13-eliminacion-cuenta", () -> email.enviarCodigoEliminacion("ana@test.com", "Ana García", "330918"));
        casos.put("14-aviso-importante", () -> email.enviarAviso("ana@test.com", "Ana García", "Coordinación " + INYECCION,
                "Entrega del plan " + INYECCION, "Recuerda subir tu plan de prácticas.\nUsa el formato oficial.", "15/10/2026"));
        casos.put("15-documento-solicitado", () -> email.enviarSolicitudDocumento("ana@test.com", "Ana García", "Tech " + INYECCION,
                "Carta de presentación", "Firmada por la coordinación " + INYECCION));
        casos.put("16-mensajes-sin-leer", () -> email.enviarMensajesSinLeer("ana@test.com", "Ana García", 3, "Tech " + INYECCION));
        casos.put("18-practica-lista-para-finalizar", () -> email.enviarPracticaListaParaFinalizar("sup@test.com", "Luis Paredes",
                "Ana " + INYECCION, 480, 480, "/supervisor/practicantes?solicitud=3"));
        casos.put("19-practica-finalizada", () -> email.enviarPracticaFinalizada("ana@test.com", "Ana García", "Luis " + INYECCION,
                "supervisor de Tech Solutions SAC", "Tech Solutions SAC", java.time.LocalDate.of(2026, 6, 1),
                java.time.LocalDate.of(2026, 9, 30), java.time.LocalDate.of(2026, 10, 2), 480, "¡Gracias por tu trabajo! " + INYECCION,
                "/estudiante/seguimiento?solicitud=3&pestana=constancia", "/estudiante/evaluaciones"));
        casos.put("20-recordatorio-evaluacion", () -> email.enviarRecordatorioEvaluacion("ana@test.com", "Ana García", "Tech " + INYECCION, 3,
                "/estudiante/evaluaciones"));
        casos.put("17-contacto-web", () -> email.enviarMensajeContacto("buzon@edutrack.test", "Visitante " + INYECCION,
                "visitante@test.com", "Consulta " + INYECCION, "Hola " + INYECCION));

        Path carpeta = Path.of("target", "correos");
        Files.createDirectories(carpeta);
        StringBuilder indice = new StringBuilder("<!doctype html><meta charset='utf-8'><title>Correos EduTrack</title>"
                + "<body style='font-family:system-ui;margin:24px'><h1>Correos de EduTrack</h1><ol>");
        for (var caso : casos.entrySet()) {
            actual[0] = caso.getKey();
            caso.getValue().run();
            String[] c = correos.get(caso.getKey());
            Files.writeString(carpeta.resolve(caso.getKey() + ".html"), c[1], StandardCharsets.UTF_8);
            indice.append("<li><a href='").append(caso.getKey()).append(".html'>").append(caso.getKey())
                  .append("</a> — ").append(org.springframework.web.util.HtmlUtils.htmlEscape(c[0])).append("</li>");
        }
        Files.writeString(carpeta.resolve("index.html"), indice.append("</ol>").toString(), StandardCharsets.UTF_8);
    }

    private static String texto(Part parte) throws Exception {
        if (parte.isMimeType("text/plain")) return (String) parte.getContent();
        if (parte.getContent() instanceof Multipart mp) {
            for (int i = 0; i < mp.getCount(); i++) {
                String t = texto(mp.getBodyPart(i));
                if (t != null) return t;
            }
        }
        return null;
    }

    private static String html(Part parte) throws Exception {
        if (parte.isMimeType("text/html")) return (String) parte.getContent();
        if (parte.getContent() instanceof Multipart mp) {
            for (int i = 0; i < mp.getCount(); i++) {
                BodyPart bp = mp.getBodyPart(i);
                String h = html(bp);
                if (h != null) return h;
            }
        }
        return null;
    }

    @Test
    void seGeneranTodosLosCorreos() {
        assertTrue(correos.size() == 23, "se esperaban 23 correos, hay " + correos.size());
        correos.forEach((k, c) -> assertTrue(c[1] != null && c[1].contains("<html"), k + " sin HTML"));
    }

    @Test
    void sinValoresSinReemplazar() {
        // Un null o un %s/%d en el correo es una variable que no se rellenó
        correos.forEach((k, c) -> {
            String texto = c[1].replaceAll("<[^>]+>", " ");
            assertFalse(texto.matches("(?s).*\bnull\b.*"), k + ": aparece 'null' en el correo");
            assertFalse(c[1].contains("%s") || c[1].contains("%d"), k + ": quedó un marcador %s/%d sin reemplazar");
            assertFalse(c[0].contains("null"), k + ": aparece 'null' en el asunto");
        });
    }

    @Test
    void nadaDeUnaInstitucionConcreta() {
        // Multi-institución: ningún correo puede nombrar una universidad fija
        correos.forEach((k, c) -> assertFalse(c[1].contains("Tecnológica del Perú") || c[1].contains("UTP"),
                k + ": nombra una institución concreta"));
    }

    @Test
    void elLogoEsLaVersionLigera() {
        correos.forEach((k, c) -> assertTrue(c[1].contains("w_144,h_144"), k + ": usa el logo original de 1 MB"));
    }

    @Test
    void cabeceraVisibleEnOutlook() {
        // Outlook de escritorio ignora los fondos en CSS: la cabecera marina va también como bgcolor
        correos.forEach((k, c) -> assertTrue(c[1].contains("bgcolor=\"#011961\"") && c[1].contains("background-color:#011961"),
                k + ": cabecera sin color de respaldo para Outlook"));
    }

    @Test
    void elTextoDeUsuariosSeEscapa() {
        correos.forEach((k, c) -> assertFalse(c[1].contains("href='http://phishing.test'"),
                k + ": el texto de un usuario aparece como HTML sin escapar"));
    }

    @Test
    void cadaCorreoTieneVersionEnTextoPlano() {
        correos.forEach((k, c) -> {
            assertTrue(c[2] != null && c[2].length() > 40, k + ": falta la parte text/plain");
            assertFalse(c[2].contains("<td") || c[2].contains("style="), k + ": el texto plano conserva HTML");
            assertTrue(c[2].contains("EduTrack"), k + ": el texto plano perdió el contenido");
        });
    }

    @Test
    void conPreencabezadoYSinEmojis() {
        correos.forEach((k, c) -> {
            assertTrue(c[1].contains("display:none;max-height:0"), k + ": sin preencabezado para la bandeja");
            assertFalse(c[1].codePoints().anyMatch(cp -> (cp >= 0x1F300 && cp <= 0x1FAFF) || (cp >= 0x2600 && cp <= 0x27BF)),
                    k + ": el correo tiene emojis");
        });
    }
}
