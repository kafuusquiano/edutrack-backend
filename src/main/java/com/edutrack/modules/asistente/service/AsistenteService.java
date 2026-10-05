package com.edutrack.modules.asistente.service;

import com.edutrack.modules.asistente.dto.ChatRequest;
import com.edutrack.modules.asistente.dto.ChatResponse;
import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.horas.dto.RegistroHorasDTO;
import com.edutrack.modules.horas.service.RegistroHorasService;
import com.edutrack.modules.solicitud.service.SolicitudService;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.LocalDate;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class AsistenteService {

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    // Modelo configurable: gemini.model=... en application.properties (opcional)
    @Value("${gemini.model:gemini-3.6-flash}")
    private String geminiModel;

    private final SolicitudService       solicitudService;
    private final RegistroHorasService   horasService;
    private final UsuarioRepository      usuarioRepository;
    private final ObjectMapper           objectMapper;
    private final AsistenteConfigService configService;

    private static final String GEMINI_BASE_URL =
            "https://generativelanguage.googleapis.com/v1beta/models/";

    // Cliente HTTP reutilizable (es thread-safe)
    private final HttpClient httpClient = HttpClient.newHttpClient();

    // ── Entry point ──────────────────────────────────────────────────────────

    public ChatResponse chat(ChatRequest request, String email) {
        try {
            Usuario usuario = usuarioRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

            AsistenteConfig config = configService.getOrCreate(email);

            String body   = buildGeminiBody(request, usuario, config);
            String raw    = callGemini(body);
            JsonNode root = objectMapper.readTree(raw);

            // Guard contra candidates vacío
            JsonNode candidates = root.path("candidates");
            if (candidates.isMissingNode() || candidates.isEmpty()) {
                JsonNode error = root.path("error");
                log.error("Gemini sin candidates. Error: {}", error.toString());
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
                    String   functionName = fc.get("name").asText();
                    JsonNode args         = fc.has("args") ? fc.get("args")
                                                           : objectMapper.createObjectNode();

                    log.info("EduBot function call: {} args: {}", functionName, args);

                    String resultado = ejecutarFuncion(functionName, args, email, usuario, config);

                    // Segunda llamada con el resultado — pasamos el part completo
                    String respuestaFinal = callGeminiConResultado(
                            request, usuario, config, functionName, args, resultado, part
                    );

                    return ChatResponse.builder()
                            .respuesta(respuestaFinal)
                            .accionEjecutada(functionName)
                            .build();
                }
            }

            // Sin function call — respuesta de texto normal
            return ChatResponse.builder()
                    .respuesta(extraerTexto(root))
                    .build();

        } catch (Exception e) {
            log.error("Error en AsistenteService: {}", e.getMessage(), e);
            return ChatResponse.builder()
                    .respuesta("Lo siento, tuve un problema al procesar tu mensaje. Intenta de nuevo.")
                    .build();
        }
    }

    // ── Tools según rol y permisos ───────────────────────────────────────────

    private List<Map<String, Object>> buildTools(Usuario usuario, AsistenteConfig config) {
        List<Map<String, Object>> declarations = new ArrayList<>();
        Rol rol = usuario.getRol();

        // ── TODOS LOS ROLES ───────────────────────────────────────────────────
        if (Boolean.TRUE.equals(config.getPuedeVerSolicitudes())) {
            declarations.add(tool(
                    "obtener_solicitudes",
                    "Obtiene la lista de solicitudes del usuario actual con su estado, empresa y fechas.",
                    Map.of("type", "object", "properties", Map.of())
            ));
        }

        // ── ESTUDIANTE ────────────────────────────────────────────────────────
        if (rol == Rol.ESTUDIANTE) {

            if (Boolean.TRUE.equals(config.getPuedeVerHoras())) {
                declarations.add(tool(
                        "obtener_horas",
                        "Obtiene el total de horas registradas y el historial del estudiante.",
                        props("solicitud_id", "integer",
                                "ID de la solicitud/práctica activa para consultar las horas")
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeCrearRegistros())) {
                declarations.add(tool(
                        "registrar_horas",
                        "Registra horas de práctica preprofesional. " +
                        "Antes de ejecutar, muestra un resumen y pide confirmación explícita al usuario.",
                        Map.of(
                                "type", "object",
                                "properties", Map.of(
                                        "solicitud_id", Map.of("type", "integer",
                                                "description", "ID de la solicitud activa"),
                                        "fecha", Map.of("type", "string",
                                                "description", "Fecha en formato YYYY-MM-DD"),
                                        "horas", Map.of("type", "integer",
                                                "description", "Cantidad de horas entre 1 y 24"),
                                        "descripcion", Map.of("type", "string",
                                                "description", "Descripción de las actividades realizadas")
                                ),
                                "required", List.of("solicitud_id", "fecha", "horas", "descripcion")
                        )
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeVerDocumentos())) {
                declarations.add(tool(
                        "obtener_documentos",
                        "Obtiene la lista de documentos subidos para una solicitud.",
                        props("solicitud_id", "integer",
                                "ID de la solicitud para consultar sus documentos")
                ));
            }
        }

        // ── EMPRESA ───────────────────────────────────────────────────────────
        if (rol == Rol.EMPRESA) {

            if (Boolean.TRUE.equals(config.getPuedeVerSolicitudes())) {
                declarations.add(tool(
                        "obtener_practicantes",
                        "Obtiene la lista de practicantes activos en la empresa.",
                        Map.of("type", "object", "properties", Map.of())
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeCambiarEstados())) {
                declarations.add(tool(
                        "cambiar_estado_solicitud",
                        "Cambia el estado de una solicitud. Estados: APROBADA, RECHAZADA, EN_CURSO, FINALIZADA. " +
                        "Pide confirmación antes de ejecutar.",
                        Map.of(
                                "type", "object",
                                "properties", Map.of(
                                        "solicitud_id", Map.of("type", "integer",
                                                "description", "ID de la solicitud"),
                                        "nuevo_estado", Map.of("type", "string",
                                                "description", "APROBADA, RECHAZADA, EN_CURSO o FINALIZADA")
                                ),
                                "required", List.of("solicitud_id", "nuevo_estado")
                        )
                ));
            }
        }

        // ── COORDINADOR ───────────────────────────────────────────────────────
        if (rol == Rol.COORDINADOR) {

            if (Boolean.TRUE.equals(config.getPuedeVerSolicitudes())) {
                declarations.add(tool(
                        "obtener_todas_solicitudes",
                        "Obtiene todas las solicitudes del sistema.",
                        props("estado", "string",
                                "Filtrar por estado: PENDIENTE, APROBADA, RECHAZADA, EN_CURSO, FINALIZADA (opcional)")
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeCambiarEstados())) {
                declarations.add(tool(
                        "cambiar_estado_solicitud",
                        "Cambia el estado de cualquier solicitud. Pide confirmación antes de ejecutar.",
                        Map.of(
                                "type", "object",
                                "properties", Map.of(
                                        "solicitud_id", Map.of("type", "integer",
                                                "description", "ID de la solicitud"),
                                        "nuevo_estado", Map.of("type", "string",
                                                "description", "Nuevo estado de la solicitud")
                                ),
                                "required", List.of("solicitud_id", "nuevo_estado")
                        )
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeVerUsuarios())) {
                declarations.add(tool(
                        "obtener_estudiantes",
                        "Obtiene la lista de estudiantes registrados en el sistema.",
                        Map.of("type", "object", "properties", Map.of())
                ));
            }
        }

        return declarations;
    }

    // ── Ejecutar función ─────────────────────────────────────────────────────

    private String ejecutarFuncion(String nombre, JsonNode args,
                                   String email, Usuario usuario,
                                   AsistenteConfig config) {
        try {
            return switch (nombre) {

                case "obtener_solicitudes" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerSolicitudes()))
                        yield error("permiso denegado");
                    yield objectMapper.writeValueAsString(
                            solicitudService.getMisSolicitudes(email)
                    );
                }

                case "obtener_horas" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerHoras()))
                        yield error("permiso denegado");
                    Long solId = args.get("solicitud_id").asLong();
                    yield objectMapper.writeValueAsString(Map.of(
                            "totalHoras", horasService.getTotalHoras(solId),
                            "historial",  horasService.getBySolicitud(solId)
                    ));
                }

                case "registrar_horas" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeCrearRegistros()))
                        yield error("permiso denegado");
                    RegistroHorasDTO dto = new RegistroHorasDTO();
                    dto.setSolicitudId(args.get("solicitud_id").asLong());
                    dto.setFecha(LocalDate.parse(args.get("fecha").asText()));
                    dto.setHoras(args.get("horas").asInt());
                    dto.setDescripcion(args.get("descripcion").asText());
                    var reg = horasService.registrar(dto);
                    log.info("EduBot: horas registradas para {}", email);
                    yield objectMapper.writeValueAsString(Map.of(
                            "exito",      true,
                            "registroId", reg.getId(),
                            "horas",      reg.getHoras(),
                            "fecha",      reg.getFecha().toString()
                    ));
                }

                case "obtener_documentos" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerDocumentos()))
                        yield error("permiso denegado");
                    yield "{\"mensaje\": \"Consulta los documentos en la sección Documentos del menú.\"}";
                }

                case "obtener_practicantes" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerSolicitudes()))
                        yield error("permiso denegado");
                    yield objectMapper.writeValueAsString(
                            solicitudService.getByEmpresa(email)
                    );
                }

                case "cambiar_estado_solicitud" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeCambiarEstados()))
                        yield error("permiso denegado");
                    Long   solId = args.get("solicitud_id").asLong();
                    String est   = args.get("nuevo_estado").asText();
                    solicitudService.updateEstado(solId, Map.of("estado", est), email);
                    log.info("EduBot: estado {} aplicado a solicitud {}", est, solId);
                    yield objectMapper.writeValueAsString(Map.of(
                            "exito",       true,
                            "solicitudId", solId,
                            "nuevoEstado", est
                    ));
                }

                case "obtener_todas_solicitudes" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerSolicitudes()))
                        yield error("permiso denegado");
                    yield objectMapper.writeValueAsString(
                            solicitudService.getAll()
                    );
                }

                case "obtener_estudiantes" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerUsuarios()))
                        yield error("permiso denegado");
                    // Datos personales de terceros: solo el coordinador (el permiso de EduBot lo edita el propio usuario)
                    if (usuario.getRol() == null || !usuario.getRol().esCoordinacion())
                        yield error("permiso denegado: solo la coordinación puede consultar estudiantes");
                    // Solo campos seguros: nunca enviar la entidad completa (incluye password)
                    List<Map<String, Object>> estudiantes = new ArrayList<>();
                    for (Usuario u : usuarioRepository.findByRol(Rol.ESTUDIANTE)) {
                        Map<String, Object> m = new LinkedHashMap<>();
                        m.put("id",      u.getId());
                        m.put("nombre",  u.getNombre());
                        m.put("email",   u.getEmail());
                        m.put("carrera", u.getCarrera() != null ? u.getCarrera() : "");
                        estudiantes.add(m);
                    }
                    yield objectMapper.writeValueAsString(estudiantes);
                }

                default -> error("función no reconocida: " + nombre);
            };
        } catch (Exception e) {
            log.error("Error ejecutando función {}: {}", nombre, e.getMessage());
            return error(e.getMessage());
        }
    }

    // ── Construir body Gemini ────────────────────────────────────────────────

    private String buildGeminiBody(ChatRequest request, Usuario usuario,
                                   AsistenteConfig config) throws Exception {
        List<Map<String, Object>> contents     = buildContents(request);
        List<Map<String, Object>> declarations = buildTools(usuario, config);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("system_instruction", Map.of(
                "parts", List.of(Map.of("text", buildSystemPrompt(usuario, config)))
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
            fcPartMap.put("thoughtSignature", functionCallPart.get("thoughtSignature").asText());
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

        List<Map<String, Object>> declarations = buildTools(usuario, config);

        Map<String, Object> body = new LinkedHashMap<>();
        body.put("system_instruction", Map.of(
                "parts", List.of(Map.of("text", buildSystemPrompt(usuario, config)))
        ));
        body.put("contents", contents);
        body.put("generationConfig", Map.of(
                "temperature",     0.3,
                "maxOutputTokens", 1024
        ));
        if (!declarations.isEmpty()) {
            body.put("tools", List.of(Map.of("function_declarations", declarations)));
        }

        String raw    = callGemini(objectMapper.writeValueAsString(body));
        JsonNode root = objectMapper.readTree(raw);

        JsonNode candidates = root.path("candidates");
        if (candidates.isMissingNode() || candidates.isEmpty()) {
            log.error("Gemini segunda llamada sin candidates: {}", root.path("error").toString());
            return "La acción se ejecutó correctamente.";
        }

        return extraerTexto(root);
    }

    // ── System prompt ─────────────────────────────────────────────────────────

    private String buildSystemPrompt(Usuario usuario, AsistenteConfig config) {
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
                Eres EduBot, asistente virtual de EduTrack (UTP).
                Ayudas con la gestión de prácticas preprofesionales.

                USUARIO:
                - Nombre: %s
                - Rol: %s
                - Carrera: %s
                - Fecha actual: %s

                SOLICITUDES ACTIVAS:
                %s

                INSTRUCCIONES:
                - Responde en español, claro y conciso (máximo 3 oraciones)
                - Para registrar horas o cambiar estados: muestra un resumen y pide confirmación antes de ejecutar
                - Si el usuario confirma con "sí", "confirmo" o similar, ejecuta la función
                - Si un permiso está desactivado, indica al usuario que lo active en Perfil → Asistente IA → Permisos
                - Puedes interactuar por voz: el usuario activa el micrófono 🎙 en el chat
                - Nunca inventes datos; usa solo las funciones disponibles
                """.formatted(
                usuario.getNombre(),
                usuario.getRol(),
                usuario.getCarrera() != null ? usuario.getCarrera() : "No especificada",
                LocalDate.now(),
                solicitudesInfo
        );
    }

    // ── Helpers ──────────────────────────────────────────────────────────────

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

    private String callGemini(String body) throws Exception {
        // La API key va en el header, no en la URL, para que no quede en logs
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(GEMINI_BASE_URL + geminiModel + ":generateContent"))
                .header("Content-Type", "application/json")
                .header("x-goog-api-key", geminiApiKey)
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

    private String extraerTexto(JsonNode root) {
        try {
            JsonNode parts = root.path("candidates").get(0)
                                 .path("content").path("parts");
            for (JsonNode part : parts) {
                if (part.has("text")) return part.get("text").asText();
            }
            JsonNode error = root.path("error");
            if (!error.isMissingNode()) {
                log.error("Gemini error: {}", error.path("message").asText());
            }
        } catch (Exception e) {
            log.error("Error extrayendo texto: {}", e.getMessage());
        }
        return "No pude procesar tu solicitud en este momento.";
    }

    private Map<String, Object> tool(String name, String description,
                                     Map<String, Object> parameters) {
        return Map.of("name", name, "description", description, "parameters", parameters);
    }

    private Map<String, Object> props(String paramName, String type, String desc) {
        return Map.of(
                "type", "object",
                "properties", Map.of(paramName, Map.of("type", type, "description", desc))
        );
    }

    private String error(String mensaje) {
        return "{\"error\": \"" + mensaje + "\"}";
    }
}