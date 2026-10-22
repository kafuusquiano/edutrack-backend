package com.edutrack.modules.asistente.service;

import com.edutrack.shared.incidencias.TipoIncidencia;
import com.edutrack.shared.incidencias.Incidencias;
import com.edutrack.modules.asistente.dto.ChatRequest;
import com.edutrack.modules.asistente.dto.ChatResponse;
import com.edutrack.modules.asistente.dto.Fuente;
import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.solicitud.service.SolicitudService;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.api.UsuarioApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
/**
 * Conversación con EduBot: arma la petición a Gemini (historial, prompt del sistema y funciones disponibles),
 * ejecuta la función que el modelo pida y hace la segunda llamada con su resultado.
 * Piezas: HerramientasAsistente (qué funciones), EjecutorHerramientas (ejecutarlas), ClienteGemini (HTTP).
 */
public class AsistenteService {

    private final SolicitudService       solicitudService;
    private final UsuarioApi      usuarioApi;
    private final ObjectMapper           objectMapper;
    private final AsistenteConfigService configService;
    private final HerramientasAsistente  herramientas;
    private final EjecutorHerramientas   ejecutor;
    private final ClienteGemini          gemini;
    private final Incidencias            incidencias;
    private final com.edutrack.modules.institucion.service.InstitucionService institucionService;

    // ── Entry point ──────────────────────────────────────────────────────────

    public ChatResponse chat(ChatRequest request, String email) {
        try {
            Usuario usuario = usuarioApi.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

            AsistenteConfig config = configService.getOrCreate(email);

            String body   = buildGeminiBody(request, usuario, config);
            String raw    = gemini.callGemini(body);
            JsonNode root = objectMapper.readTree(raw);

            // Guard contra candidates vacío
            JsonNode candidates = root.path("candidates");
            if (candidates.isMissingNode() || candidates.isEmpty()) {
                JsonNode error = root.path("error");
                log.error("Gemini sin candidates. Error: {}", error.toString());
                incidencias.registrar(TipoIncidencia.EDUBOT_NO_DISPONIBLE, "chat de EduBot",
                        "EDUBOT|" + error.path("code").asString("sin código"), "Gemini respondió: " + error, java.util.Map.of());
                return ChatResponse.builder()
                        .respuesta("Lo siento, el asistente no está disponible en este momento. Intenta de nuevo.")
                        .build();
            }

            JsonNode candidate = candidates.get(0);
            JsonNode parts     = candidate.path("content").path("parts");

            // Buscar function call
            for (JsonNode part : parts) {
                if (part.has("functionCall")) {
                    JsonNode fc           = part.get("functionCall");
                    String   functionName = fc.get("name").asString();
                    JsonNode args         = fc.has("args") ? fc.get("args")
                                                           : objectMapper.createObjectNode();

                    log.info("EduBot function call: {} args: {}", functionName, args);

                    String resultado = ejecutor.ejecutarFuncion(functionName, args, email, usuario, config);
                    boolean busqueda = "buscar_en_internet".equals(functionName);

                    // Segunda llamada con el resultado — pasamos el part completo
                    String respuestaFinal = callGeminiConResultado(
                            request, usuario, config, functionName, args, resultado, part
                    );

                    return ChatResponse.builder()
                            .respuesta(respuestaFinal)
                            .accionEjecutada(busqueda ? null : functionName)
                            .fuentes(busqueda ? fuentesDe(resultado) : null)
                            .build();
                }
            }

            // Sin function call — respuesta de texto normal
            return ChatResponse.builder()
                    .respuesta(gemini.extraerTexto(root))
                    .build();

        } catch (Exception e) {
            log.error("Error en AsistenteService: {}", e.getMessage(), e);
            incidencias.registrar(TipoIncidencia.EDUBOT_NO_DISPONIBLE, "chat de EduBot",
                    "EDUBOT|" + Incidencias.causa(e), e, java.util.Map.of());
            return ChatResponse.builder()
                    .respuesta("Lo siento, tuve un problema al procesar tu mensaje. Intenta de nuevo.")
                    .build();
        }
    }

    // ── Construir body Gemini ────────────────────────────────────────────────

    private String buildGeminiBody(ChatRequest request, Usuario usuario,
                                   AsistenteConfig config) throws Exception {
        List<Map<String, Object>> contents     = buildContents(request);
        List<Map<String, Object>> declarations = herramientas.buildTools(usuario, config);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("system_instruction", Map.of(
                "parts", List.of(Map.of("text", buildSystemPrompt(usuario, config, Boolean.TRUE.equals(request.getVoz()))))
        ));
        body.put("contents", contents);
        body.put("generationConfig", Map.of(
                "temperature",     0.3,
                "maxOutputTokens", 1024
        ));
        if (!declarations.isEmpty()) {
            body.put("tools", List.of(Map.of("function_declarations", declarations)));
            body.put("tool_config", Map.of(
                    "function_calling_config", Map.of("mode", "AUTO")
            ));
        }
        return objectMapper.writeValueAsString(body);
    }

    // ── Segunda llamada con resultado de función ─────────────────────────────

    private String callGeminiConResultado(ChatRequest request, Usuario usuario,
                                          AsistenteConfig config,
                                          String functionName, JsonNode args,
                                          String resultado,
                                          JsonNode functionCallPart) throws Exception {
        List<Map<String, Object>> contents = buildContents(request);

        // Part del model con el functionCall original
        Map<String, Object> fcPartMap = new LinkedHashMap<>();
        fcPartMap.put("functionCall", Map.of("name", functionName, "args", args));
        if (functionCallPart.has("thoughtSignature")) {
            fcPartMap.put("thoughtSignature", functionCallPart.get("thoughtSignature").asString());
        }
        contents.add(Map.of("role", "model", "parts", List.of(fcPartMap)));

        // Resultado de la función
        Object resultadoObj;
        try {
            resultadoObj = objectMapper.readValue(resultado, Object.class);
        } catch (Exception e) {
            resultadoObj = Map.of("resultado", resultado);
        }

        contents.add(Map.of(
                "role", "user",
                "parts", List.of(Map.of(
                        "functionResponse", Map.of(
                                "name",     functionName,
                                "response", Map.of("content", resultadoObj)
                        )
                ))
        ));

        List<Map<String, Object>> declarations = herramientas.buildTools(usuario, config);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("system_instruction", Map.of(
                "parts", List.of(Map.of("text", buildSystemPrompt(usuario, config, Boolean.TRUE.equals(request.getVoz()))))
        ));
        body.put("contents", contents);
        body.put("generationConfig", Map.of(
                "temperature",     0.3,
                "maxOutputTokens", 1024
        ));
        if (!declarations.isEmpty()) {
            body.put("tools", List.of(Map.of("function_declarations", declarations)));
            // La segunda llamada debe responder en texto: una nueva llamada a función no se ejecutaría
            body.put("tool_config", Map.of("function_calling_config", Map.of("mode", "NONE")));
        }

        String raw    = gemini.callGemini(objectMapper.writeValueAsString(body));
        JsonNode root = objectMapper.readTree(raw);

        JsonNode candidates = root.path("candidates");
        if (candidates.isMissingNode() || candidates.isEmpty()) {
            log.error("Gemini segunda llamada sin candidates: {}", root.path("error").toString());
            return "La acción se ejecutó correctamente.";
        }

        return gemini.extraerTexto(root);
    }

    // ── System prompt ─────────────────────────────────────────────────────────

    private String buildSystemPrompt(Usuario usuario, AsistenteConfig config, boolean voz) {
        String solicitudesInfo = "Sin solicitudes activas";
        if (Boolean.TRUE.equals(config.getPuedeVerSolicitudes())) {
            try {
                var solicitudes = solicitudService.getMisSolicitudes(usuario.getEmail());
                if (!solicitudes.isEmpty()) {
                    StringBuilder sb = new StringBuilder();
                    for (var s : solicitudes) {
                        sb.append("- ID ").append(s.getId())
                          .append(": ").append(s.getEmpresa() != null
                                  ? s.getEmpresa().getNombre() : "N/A")
                          .append(" | Estado: ").append(s.getEstado())
                          .append(" | ").append(s.getFechaInicio())
                          .append(" → ").append(s.getFechaFin()).append("\n");
                    }
                    solicitudesInfo = sb.toString();
                }
            } catch (Exception ignored) {}
        }

        return """
                Eres EduBot, asistente virtual de EduTrack (%s).
                Ayudas con la gestión de prácticas preprofesionales.

                USUARIO:
                - Nombre: %s
                - Rol: %s
                - Carrera: %s
                - Fecha actual: %s

                SOLICITUDES ACTIVAS:
                %s

                INSTRUCCIONES:
                - Responde en español, claro y conciso (máximo 3 oraciones; hasta 5 si explicas un tema general)
                - También respondes preguntas generales o personales (estudios, cultura general, consejos,
                  explicaciones). Si la respuesta depende de información actual o que cambia (noticias, fechas,
                  datos públicos), usa buscar_en_internet y no inventes
                - Para registrar horas o cambiar estados: muestra un resumen y pide confirmación antes de ejecutar
                - Si el usuario confirma con "sí", "confirmo" o similar, ejecuta la función
                - Si un permiso está desactivado, indica al usuario que lo active en Configuración → Asistente IA
                - Para los datos de la práctica del usuario usa solo las funciones de EduTrack; nunca los inventes
                - El usuario puede conversar contigo por voz con el botón «Conversar por voz» del chat
                %s""".formatted(
                nombreInstitucion(usuario),
                usuario.getNombre(),
                usuario.getRol(),
                usuario.getCarrera() != null ? usuario.getCarrera() : "No especificada",
                LocalDate.now(),
                solicitudesInfo,
                voz ? """
                      - MODO VOZ: tu respuesta se leerá en voz alta. Escribe texto plano en 1 a 3 oraciones, sin
                        listas, viñetas, asteriscos, emojis ni enlaces; di las fechas y cantidades con palabras naturales
                      """ : ""
        );
    }

    /** Nombre de la institución del usuario (antes el prompt decía "UTP" para todas) */
    private String nombreInstitucion(Usuario usuario) {
        try {
            return institucionService.getById(usuario.getInstitucionId()).getNombre();
        } catch (Exception e) {
            return "su institución";
        }
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

    /** Fuentes que devolvió buscar_en_internet (lista vacía si la búsqueda no trajo ninguna). */
    private List<Fuente> fuentesDe(String resultado) {
        List<Fuente> fuentes = new ArrayList<>();
        try {
            for (JsonNode f : objectMapper.readTree(resultado).path("fuentes")) {
                fuentes.add(new Fuente(f.path("titulo").asString(""), f.path("url").asString("")));
            }
        } catch (Exception e) {
            log.warn("No se pudieron leer las fuentes de la búsqueda: {}", e.getMessage());
        }
        return fuentes;
    }

    private List<Map<String, Object>> buildContents(ChatRequest request) {
        List<Map<String, Object>> contents = new ArrayList<>();
        if (request.getHistorial() != null) {
            for (var msg : request.getHistorial()) {
                contents.add(Map.of(
                        "role",  msg.getRol(),
                        "parts", List.of(Map.of("text", msg.getTexto()))
                ));
            }
        }
        contents.add(Map.of(
                "role",  "user",
                "parts", List.of(Map.of("text", request.getMensaje()))
        ));
        return contents;
    }
}
