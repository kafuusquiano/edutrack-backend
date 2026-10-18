package com.edutrack.modules.asistente.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;

/** Llamada HTTP a la API de Gemini (con reintentos ante 503) y lectura del texto de la respuesta. */
@Component
@RequiredArgsConstructor
@Slf4j
public class ClienteGemini {

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    // Modelo configurable: gemini.model=... en application.properties (opcional)
    @Value("${gemini.model:gemini-3.6-flash}")
    private String geminiModel;

    private final ObjectMapper objectMapper;

    private static final String GEMINI_BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";

    // Cliente HTTP reutilizable (es thread-safe)
    // Con límites de espera: un Gemini que no responde no deja el hilo de la petición bloqueado
    // (al vencer, AsistenteService responde "Intenta de nuevo")
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final Duration ESPERA_RESPUESTA = Duration.ofSeconds(60);

    public String callGemini(String body) throws Exception {
        // La API key va en el header, no en la URL, para que no quede en logs
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(GEMINI_BASE_URL + geminiModel + ":generateContent"))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", geminiApiKey)
                .timeout(ESPERA_RESPUESTA)
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();

        for (int intento = 1; intento <= 3; intento++) {
            String response = httpClient.send(req, HttpResponse.BodyHandlers.ofString()).body();
            JsonNode root = objectMapper.readTree(response);
            int code = root.path("error").path("code").asInt(0);

            if (code == 503) {
                log.warn("Gemini 503 - intento {}/3, reintentando en {}s...", intento, intento * 2);
                Thread.sleep(intento * 2000L);
                continue;
            }

            log.debug("Gemini response: {}", response);
            return response;
        }

        return "{\"error\": {\"code\": 503, \"message\": \"Servicio no disponible tras 3 intentos\"}}";
    }

    public String extraerTexto(JsonNode root) {
        try {
            JsonNode parts = root.path("candidates").get(0)
                                 .path("content").path("parts");
            for (JsonNode part : parts) {
                if (part.has("text")) return part.get("text").asString();
            }
            JsonNode error = root.path("error");
            if (!error.isMissingNode()) {
                log.error("Gemini error: {}", error.path("message").asString());
            }
        } catch (Exception e) {
            log.error("Error extrayendo texto: {}", e.getMessage());
        }
        return "No pude procesar tu solicitud en este momento.";
    }
}
