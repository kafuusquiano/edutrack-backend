package com.edutrack.config;

import jakarta.mail.Address;
import jakarta.mail.Message;
import jakarta.mail.Multipart;
import jakarta.mail.Part;
import jakarta.mail.internet.InternetAddress;
import jakarta.mail.internet.MimeMessage;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.JavaMailSenderImpl;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.node.ArrayNode;
import tools.jackson.databind.node.ObjectNode;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Envío de correo por la API HTTPS de Brevo, para hosting que bloquea SMTP (el plan gratis de Render corta los
 * puertos 25, 465 y 587). Solo cambia el transporte: EmailService y CorreoIncidencias arman el mismo MimeMessage
 * (remitente, destinatarios, asunto, texto plano + HTML y responder-a) y aquí se traduce al JSON de la API.
 * Se activa con BREVO_API_KEY (ver MailConfig); sin ella se usa SMTP como siempre.
 */
class EnvioCorreoBrevo extends JavaMailSenderImpl {

    private static final URI API = URI.create("https://api.brevo.com/v3/smtp/email");

    private final URI api;
    private final String apiKey;
    private final ObjectMapper json;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();

    EnvioCorreoBrevo(String apiKey, ObjectMapper json) {
        this(API, apiKey, json);
    }

    /** Con otra URL de la API: lo usan las pruebas */
    EnvioCorreoBrevo(URI api, String apiKey, ObjectMapper json) {
        this.api = api;
        this.apiKey = apiKey;
        this.json = json;
    }

    @Override
    protected void doSend(MimeMessage[] mensajes, Object[] originales) {
        Map<Object, Exception> fallidos = new LinkedHashMap<>();
        for (int i = 0; i < mensajes.length; i++) {
            try {
                enviar(mensajes[i]);
            } catch (Exception e) {
                fallidos.put(originales != null ? originales[i] : mensajes[i], e);
            }
        }
        if (!fallidos.isEmpty()) throw new MailSendException(fallidos);
    }

    private void enviar(MimeMessage m) throws Exception {
        m.saveChanges();   // fija las cabeceras de tipo de cada parte, como hace el envío SMTP
        ObjectNode cuerpo = json.createObjectNode();

        InternetAddress de = (InternetAddress) m.getFrom()[0];
        ObjectNode remitente = cuerpo.putObject("sender");
        remitente.put("email", de.getAddress());
        if (de.getPersonal() != null) remitente.put("name", de.getPersonal());

        ArrayNode para = cuerpo.putArray("to");
        for (Address a : m.getRecipients(Message.RecipientType.TO)) para.addObject().put("email", ((InternetAddress) a).getAddress());

        cuerpo.put("subject", m.getSubject());
        // getReplyTo() devuelve el remitente si no hay cabecera: solo se envía cuando se fijó a propósito
        if (m.getHeader("Reply-To", null) != null) {
            cuerpo.putObject("replyTo").put("email", ((InternetAddress) m.getReplyTo()[0]).getAddress());
        }

        String[] contenido = new String[2];   // [texto plano, HTML]
        recorrer(m, contenido);
        if (contenido[1] != null) cuerpo.put("htmlContent", contenido[1]);
        if (contenido[0] != null) cuerpo.put("textContent", contenido[0]);

        HttpRequest peticion = HttpRequest.newBuilder(api)
                .timeout(Duration.ofSeconds(20))
                .header("api-key", apiKey)
                .header("content-type", "application/json")
                .header("accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(json.writeValueAsString(cuerpo)))
                .build();
        HttpResponse<String> respuesta = http.send(peticion, HttpResponse.BodyHandlers.ofString());
        if (respuesta.statusCode() / 100 != 2) {
            String detalle = respuesta.body() == null ? "" : respuesta.body();
            throw new MailSendException("Brevo respondió " + respuesta.statusCode() + ": "
                    + detalle.substring(0, Math.min(300, detalle.length())));
        }
    }

    /** Busca la primera parte de texto plano y la primera HTML dentro del multipart (alternative / mixed). */
    private static void recorrer(Part parte, String[] contenido) throws Exception {
        Object valor = parte.getContent();
        if (valor instanceof Multipart mp) {
            for (int i = 0; i < mp.getCount(); i++) recorrer(mp.getBodyPart(i), contenido);
        } else if (Part.ATTACHMENT.equalsIgnoreCase(parte.getDisposition()) || !(valor instanceof String texto)) {
            // Los correos de EduTrack no llevan adjuntos; si alguno los tuviera, se envía sin ellos
        } else if (parte.isMimeType("text/html")) {
            if (contenido[1] == null) contenido[1] = texto;
        } else if (contenido[0] == null) {
            contenido[0] = texto;
        }
    }
}
