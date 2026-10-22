package com.edutrack.config;
// Envío por la API de Brevo: el MimeMessage que arma EmailService (multipart con texto plano + HTML, remitente con
// nombre y responder-a) llega como el JSON que espera la API; un error de la API se informa como MailSendException
import com.sun.net.httpserver.HttpServer;
import jakarta.mail.internet.MimeMessage;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mail.MailSendException;
import org.springframework.mail.javamail.MimeMessageHelper;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.*;

class EnvioCorreoBrevoTest {

    private final ObjectMapper json = JsonMapper.builder().build();
    private final AtomicReference<String> cuerpo = new AtomicReference<>();
    private final AtomicReference<String> clave = new AtomicReference<>();
    private final AtomicInteger estado = new AtomicInteger(201);
    private HttpServer servidor;
    private EnvioCorreoBrevo envio;

    @BeforeEach
    void iniciar() throws Exception {
        servidor = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        servidor.createContext("/v3/smtp/email", ex -> {
            cuerpo.set(new String(ex.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            clave.set(ex.getRequestHeaders().getFirst("api-key"));
            byte[] r = "{\"messageId\":\"<x@brevo>\"}".getBytes(StandardCharsets.UTF_8);
            ex.sendResponseHeaders(estado.get(), r.length);
            ex.getResponseBody().write(r);
            ex.close();
        });
        servidor.start();
        URI api = URI.create("http://127.0.0.1:" + servidor.getAddress().getPort() + "/v3/smtp/email");
        envio = new EnvioCorreoBrevo(api, "clave-de-prueba", json);
    }

    @AfterEach
    void detener() {
        servidor.stop(0);
    }

    private MimeMessage mensaje(String responderA) throws Exception {
        MimeMessage m = envio.createMimeMessage();
        MimeMessageHelper h = new MimeMessageHelper(m, true, "UTF-8");
        h.setFrom("no-responder@edutrack.test", "EduTrack");
        h.setTo("ana@test.com");
        h.setSubject("Tu código de verificación – EduTrack");
        h.setText("Tu código es 123456", "<p>Tu código es <b>123456</b></p>");
        if (responderA != null) h.setReplyTo(responderA);
        return m;
    }

    @Test
    void traduceElMensajeAlJsonDeLaApi() throws Exception {
        envio.send(mensaje(null));
        JsonNode j = json.readTree(cuerpo.get());
        assertEquals("clave-de-prueba", clave.get());
        assertEquals("no-responder@edutrack.test", j.path("sender").path("email").asString());
        assertEquals("EduTrack", j.path("sender").path("name").asString());
        assertEquals("ana@test.com", j.path("to").get(0).path("email").asString());
        assertEquals("Tu código de verificación – EduTrack", j.path("subject").asString());
        assertEquals("<p>Tu código es <b>123456</b></p>", j.path("htmlContent").asString());
        assertEquals("Tu código es 123456", j.path("textContent").asString());
        assertTrue(j.path("replyTo").isMissingNode(), "sin responder-a explícito no se envía");
    }

    @Test
    void incluyeResponderACuandoSeFija() throws Exception {
        envio.send(mensaje("visitante@correo.com"));
        assertEquals("visitante@correo.com", json.readTree(cuerpo.get()).path("replyTo").path("email").asString());
    }

    @Test
    void unErrorDeLaApiSeInformaComoFalloDeEnvio() throws Exception {
        estado.set(401);
        MimeMessage m = mensaje(null);
        MailSendException e = assertThrows(MailSendException.class, () -> envio.send(m));
        assertTrue(e.getFailedMessages().values().iterator().next().getMessage().contains("401"));
    }
}
