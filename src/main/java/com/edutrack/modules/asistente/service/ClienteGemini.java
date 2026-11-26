package com.edutrack.modules.asistente.service;

import com.edutrack.modules.asistente.dto.Fuente;
import io.micrometer.core.instrument.MeterRegistry;
import io.micrometer.core.instrument.Timer;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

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
    // Métrica edutrack.gemini.llamadas: duración de cada llamada y su resultado (ok, error_<código>, excepcion)
    private final MeterRegistry meterRegistry;

    private static final String GEMINI_BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";

    // Cliente HTTP reutilizable (es thread-safe)
    // Con límites de espera: un Gemini que no responde no deja el hilo de la petición bloqueado
    // (al vencer, AsistenteService responde "Intenta de nuevo")
    private final HttpClient httpClient = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final Duration ESPERA_RESPUESTA = Duration.ofSeconds(60);

    public String callGemini(String body) throws Exception {
        Timer.Sample muestra = Timer.start(meterRegistry);
        String resultado = "excepcion";
        try {
            String response = llamar(body);
            int code = objectMapper.readTree(response).path("error").path("code").asInt(0);
            resultado = code == 0 ? "ok" : "error_" + code;
            return response;
        } finally {
            muestra.stop(Timer.builder("edutrack.gemini.llamadas")
                    .description("Llamadas de EduBot a la API de Gemini")
                    .tag("modelo", geminiModel)
                    .tag("resultado", resultado)
                    .publishPercentiles(0.5, 0.95)
                    .register(meterRegistry));
        }
    }

    private String llamar(String body) throws Exception {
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

    /** Resultado de una búsqueda con Google: respuesta redactada por Gemini y las páginas en que se basó. */
    public record Busqueda(String texto, List<Fuente> fuentes) {}

    /**
     * Llamada aparte con la herramienta google_search (grounding). Va separada de las funciones de EduTrack para no
     * depender de que el modelo admita ambas herramientas en la misma petición.
     */
    public Busqueda buscarEnInternet(String consulta) throws Exception {
        Map<String, Object> body = Map.of(
                "contents", List.of(Map.of("role", "user", "parts", List.of(Map.of("text",
                        "Responde en español, en pocas oraciones y con datos verificables: " + consulta)))),
                "tools", List.of(Map.of("google_search", Map.of())),
                "generationConfig", Map.of("temperature", 0.3, "maxOutputTokens", 800));
        JsonNode root = objectMapper.readTree(callGemini(objectMapper.writeValueAsString(body)));

        StringBuilder texto = new StringBuilder();
        JsonNode candidato = root.path("candidates").path(0);
        for (JsonNode part : candidato.path("content").path("parts")) {
            if (part.has("text")) texto.append(part.get("text").asString());
        }
        if (texto.isEmpty()) {
            // Sin búsqueda (p. ej. cuota de Google Search agotada en el plan gratuito): texto null y quien llama
            // le pide al modelo que responda con su conocimiento general
            log.warn("Búsqueda sin texto: {}", root.path("error").path("message").asString(""));
            return new Busqueda(null, List.of());
        }

        // Fuentes únicas, como máximo 5
        Map<String, Fuente> fuentes = new LinkedHashMap<>();
        for (JsonNode chunk : candidato.path("groundingMetadata").path("groundingChunks")) {
            JsonNode web = chunk.path("web");
            String url = web.path("uri").asString("");
            if (!url.isBlank() && fuentes.size() < 5) {
                fuentes.putIfAbsent(url, new Fuente(web.path("title").asString(url), url));
            }
        }
        return new Busqueda(texto.toString().strip(), List.copyOf(fuentes.values()));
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
