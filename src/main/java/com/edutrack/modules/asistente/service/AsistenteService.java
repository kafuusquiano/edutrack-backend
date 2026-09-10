package com.edutrack.modules.asistente.service;

import com.edutrack.modules.asistente.dto.ChatRequest;
import com.edutrack.modules.asistente.dto.ChatResponse;
import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.asistente.service.AsistenteConfigService;
import com.edutrack.modules.documento.service.DocumentoService;
import com.edutrack.modules.horas.dto.RegistroHorasDTO;
import com.edutrack.modules.horas.service.RegistroHorasService;
import com.edutrack.modules.solicitud.service.SolicitudService;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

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

    private final SolicitudService     solicitudService;
    private final RegistroHorasService horasService;
    private final UsuarioRepository    usuarioRepository;
    private final ObjectMapper         objectMapper;
    private final AsistenteConfigService configService;

    // FIX 1 — modelo correcto: gemini-2.0-flash (no existe gemini-3.5-flash-lite)
    private static final String GEMINI_URL =
        "https://generativelanguage.googleapis.com/v1beta/models/gemini-2.0-flash:generateContent?key=";

    // ── Entry point ──────────────────────────────────────────────────────────

    public ChatResponse chat(ChatRequest request, String email) {
        try {
            Usuario usuario = usuarioRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

            AsistenteConfig config = configService.getOrCreate(email);

            // 1. Construir la request con tools según permisos
            String body = buildGeminiBody(request, usuario, config);

            // 2. Llamar a Gemini
            String geminiRaw = callGemini(body);
            JsonNode root     = objectMapper.readTree(geminiRaw);

            // FIX 2 — Guard contra candidates vacío o nulo (evita NPE)
            JsonNode candidates = root.path("candidates");
            if (candidates.isMissingNode() || candidates.isEmpty()) {
                JsonNode error = root.path("error");
                log.error("Gemini sin candidates. Error: {}", error.toString());
                return ChatResponse.builder()
                        .respuesta("Lo siento, el asistente no está disponible en este momento.")
                        .build();
            }

            // 3. Verificar si Gemini quiere llamar una función
            JsonNode candidate = candidates.get(0);
            JsonNode parts     = candidate.path("content").path("parts");

            for (JsonNode part : parts) {
                if (part.has("functionCall")) {
                    // 4. Ejecutar la función y obtener resultado
                    JsonNode fc           = part.get("functionCall");
                    String   functionName = fc.get("name").asText();
                    JsonNode args         = fc.get("args");

                    String resultado = ejecutarFuncion(functionName, args, email, usuario, config);

                    // 5. Segunda llamada a Gemini con el resultado de la función
                    String respuestaFinal = callGeminiConResultado(
                        request, usuario, config, functionName, args, resultado
                    );

                    return ChatResponse.builder()
                            .respuesta(respuestaFinal)
                            .accionEjecutada(functionName)
                            .build();
                }
            }

            // Sin function call — respuesta de texto normal
            String texto = extraerTexto(root);
            return ChatResponse.builder().respuesta(texto).build();

        } catch (Exception e) {
            log.error("Error en AsistenteService: {}", e.getMessage(), e);
            return ChatResponse.builder()
                    .respuesta("Lo siento, tuve un problema al procesar tu mensaje. Intenta de nuevo.")
                    .build();
        }
    }

    // ── Tools disponibles según rol y permisos ───────────────────────────────

    private List<Map<String, Object>> buildTools(Usuario usuario, AsistenteConfig config) {
        List<Map<String, Object>> declarations = new ArrayList<>();
        Rol rol = usuario.getRol();

        // ── TOOLS COMUNES A TODOS LOS ROLES ──────────────────────────────────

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
                    "Obtiene el total de horas registradas y el historial de registros del estudiante.",
                    props(
                        "solicitud_id", "integer",
                        "ID de la solicitud/práctica activa para consultar las horas"
                    )
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeCrearRegistros())) {
                declarations.add(tool(
                    "registrar_horas",
                    "Registra horas de práctica preprofesional para el estudiante. " +
                    "IMPORTANTE: Antes de ejecutar, muestra un resumen y pide confirmación explícita al usuario.",
                    Map.of(
                        "type", "object",
                        "properties", Map.of(
                            "solicitud_id",  Map.of("type", "integer", "description", "ID de la solicitud activa"),
                            "fecha",         Map.of("type", "string",  "description", "Fecha en formato YYYY-MM-DD"),
                            "horas",         Map.of("type", "integer", "description", "Cantidad de horas (1-24)"),
                            "descripcion",   Map.of("type", "string",  "description", "Descripción de las actividades realizadas")
                        ),
                        "required", List.of("solicitud_id", "fecha", "horas", "descripcion")
                    )
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeVerDocumentos())) {
                declarations.add(tool(
                    "obtener_documentos",
                    "Obtiene la lista de documentos subidos por el estudiante.",
                    props(
                        "solicitud_id", "integer",
                        "ID de la solicitud para consultar sus documentos"
                    )
                ));
            }
        }

        // ── EMPRESA ───────────────────────────────────────────────────────────

        if (rol == Rol.EMPRESA) {
            if (Boolean.TRUE.equals(config.getPuedeVerSolicitudes())) {
                declarations.add(tool(
                    "obtener_practicantes",
                    "Obtiene la lista de practicantes activos en la empresa con su progreso.",
                    Map.of("type", "object", "properties", Map.of())
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeCambiarEstados())) {
                declarations.add(tool(
                    "cambiar_estado_solicitud",
                    "Cambia el estado de una solicitud de práctica. " +
                    "Estados válidos: APROBADA, RECHAZADA, EN_CURSO, FINALIZADA. " +
                    "IMPORTANTE: Confirmar con el usuario antes de ejecutar.",
                    Map.of(
                        "type", "object",
                        "properties", Map.of(
                            "solicitud_id", Map.of("type", "integer", "description", "ID de la solicitud"),
                            "nuevo_estado", Map.of("type", "string",  "description", "Nuevo estado: APROBADA, RECHAZADA, EN_CURSO o FINALIZADA")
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
                    "Obtiene todas las solicitudes del sistema con filtros opcionales por estado.",
                    props("estado", "string", "Filtrar por estado: PENDIENTE, APROBADA, RECHAZADA, EN_CURSO, FINALIZADA (opcional)")
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeCambiarEstados())) {
                declarations.add(tool(
                    "cambiar_estado_solicitud",
                    "Cambia el estado de cualquier solicitud del sistema. " +
                    "IMPORTANTE: Confirmar con el usuario antes de ejecutar.",
                    Map.of(
                        "type", "object",
                        "properties", Map.of(
                            "solicitud_id", Map.of("type", "integer", "description", "ID de la solicitud"),
                            "nuevo_estado", Map.of("type", "string",  "description", "Nuevo estado")
                        ),
                        "required", List.of("solicitud_id", "nuevo_estado")
                    )
                ));
            }

            if (Boolean.TRUE.equals(config.getPuedeVerUsuarios())) {
                declarations.add(tool(
                    "obtener_estudiantes",
                    "Obtiene la lista de estudiantes registrados en el sistema con su información.",
                    Map.of("type", "object", "properties", Map.of())
                ));
            }
        }

        return declarations;
    }

    // ── Ejecutar función llamada por Gemini ──────────────────────────────────

    private String ejecutarFuncion(String nombre, JsonNode args,
                                    String email, Usuario usuario,
                                    AsistenteConfig config) {
        try {
            return switch (nombre) {

                case "obtener_solicitudes" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerSolicitudes()))
                        yield "Error: permiso denegado";
                    var lista = solicitudService.getMisSolicitudes(email);
                    yield objectMapper.writeValueAsString(lista);
                }

                case "obtener_horas" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerHoras()))
                        yield "Error: permiso denegado";
                    Long solId = args.get("solicitud_id").asLong();
                    var total  = horasService.getTotalHoras(solId);
                    var hist   = horasService.getBySolicitud(solId);
                    yield objectMapper.writeValueAsString(
                        Map.of("totalHoras", total, "historial", hist)
                    );
                }

                case "registrar_horas" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeCrearRegistros()))
                        yield "Error: permiso denegado";
                    RegistroHorasDTO dto = new RegistroHorasDTO();
                    dto.setSolicitudId(args.get("solicitud_id").asLong());
                    dto.setFecha(LocalDate.parse(args.get("fecha").asText()));
                    dto.setHoras(args.get("horas").asInt());
                    dto.setDescripcion(args.get("descripcion").asText());
                    var resultado = horasService.registrar(dto);
                    log.info("EduBot: Horas registradas para {}", email);
                    yield objectMapper.writeValueAsString(
                        Map.of("exito", true, "registroId", resultado.getId(),
                               "horas", resultado.getHoras(), "fecha", resultado.getFecha())
                    );
                }

                case "obtener_documentos" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerDocumentos()))
                        yield "Error: permiso denegado";
                    Long solId = args.get("solicitud_id").asLong();
                    yield "{\"mensaje\": \"Función disponible - conectar con DocumentoService\"}";
                }

                case "obtener_practicantes" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerSolicitudes()))
                        yield "Error: permiso denegado";
                    var lista = solicitudService.getByEmpresa(email);
                    yield objectMapper.writeValueAsString(lista);
                }

                case "cambiar_estado_solicitud" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeCambiarEstados()))
                        yield "Error: permiso denegado";
                    Long solId  = args.get("solicitud_id").asLong();
                    String est  = args.get("nuevo_estado").asText();
                    solicitudService.updateEstado(solId, Map.of("estado", est), email);
                    log.info("EduBot: Estado {} aplicado a solicitud {}", est, solId);
                    yield objectMapper.writeValueAsString(
                        Map.of("exito", true, "solicitudId", solId, "nuevoEstado", est)
                    );
                }

                case "obtener_todas_solicitudes" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerSolicitudes()))
                        yield "Error: permiso denegado";
                    var lista = solicitudService.getAll();
                    yield objectMapper.writeValueAsString(lista);
                }

                case "obtener_estudiantes" -> {
                    if (!Boolean.TRUE.equals(config.getPuedeVerUsuarios()))
                        yield "Error: permiso denegado";
                    var lista = usuarioRepository.findByRol(Rol.ESTUDIANTE);
                    yield objectMapper.writeValueAsString(lista);
                }

                default -> "Función no reconocida: " + nombre;
            };
        } catch (Exception e) {
            log.error("Error ejecutando función {}: {}", nombre, e.getMessage());
            return "{\"error\": \"" + e.getMessage() + "\"}";
        }
    }

    // ── Construir body Gemini con tools ──────────────────────────────────────

    private String buildGeminiBody(ChatRequest request, Usuario usuario,
                                    AsistenteConfig config) throws Exception {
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
            body.put("tools", List.of(
                Map.of("function_declarations", declarations)
            ));
            body.put("tool_config", Map.of(
                "function_calling_config", Map.of("mode", "AUTO")
            ));
        }

        return objectMapper.writeValueAsString(body);
    }

    // ── Segunda llamada con resultado de la función ──────────────────────────

    private String callGeminiConResultado(ChatRequest request, Usuario usuario,
                                           AsistenteConfig config,
                                           String functionName, JsonNode args,
                                           String resultado) throws Exception {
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

        contents.add(Map.of(
            "role", "model",
            "parts", List.of(Map.of(
                "functionCall", Map.of(
                    "name", functionName,
                    "args", args
                )
            ))
        ));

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
            body.put("tools", List.of(
                Map.of("function_declarations", declarations)
            ));
        }

        String raw    = callGemini(objectMapper.writeValueAsString(body));
        JsonNode root = objectMapper.readTree(raw);
        return extraerTexto(root);
    }

    // ── System prompt ─────────────────────────────────────────────────────────

    private String buildSystemPrompt(Usuario usuario, AsistenteConfig config) {
        String solicitudesInfo = "";
        if (Boolean.TRUE.equals(config.getPuedeVerSolicitudes())) {
            try {
                var solicitudes = solicitudService.getMisSolicitudes(usuario.getEmail());
                if (!solicitudes.isEmpty()) {
                    StringBuilder sb = new StringBuilder();
                    for (var s : solicitudes) {
                        sb.append("- ID ").append(s.getId())
                          .append(": ").append(s.getEmpresa() != null ? s.getEmpresa().getNombre() : "N/A")
                          .append(" | Estado: ").append(s.getEstado())
                          .append(" | ").append(s.getFechaInicio()).append(" → ").append(s.getFechaFin())
                          .append("\n");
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
            - Responde en español, de forma clara y concisa (máximo 3 oraciones)
            - Para acciones destructivas (cambiar estados, registrar horas),
              SIEMPRE muestra un resumen y pide confirmación antes de ejecutar
            - Si el usuario confirma, ejecuta la función correspondiente
            - Si el permiso está desactivado, explica amablemente que debe
              activarlo en Perfil → Asistente IA → Permisos
            - Puedes hablar por voz: el usuario puede activar el micrófono 🎙
            - Nunca inventes datos; usa solo las funciones disponibles
            """.formatted(
                usuario.getNombre(),
                usuario.getRol(),
                usuario.getCarrera() != null ? usuario.getCarrera() : "No especificada",
                LocalDate.now(),
                solicitudesInfo.isEmpty() ? "Sin solicitudes activas" : solicitudesInfo
            );
    }

    // ── HTTP helpers ─────────────────────────────────────────────────────────

    private String callGemini(String body) throws Exception {
        HttpClient client = HttpClient.newHttpClient();
        HttpRequest req = HttpRequest.newBuilder()
                .uri(URI.create(GEMINI_URL + geminiApiKey))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        return client.send(req, HttpResponse.BodyHandlers.ofString()).body();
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

    // ── Helpers para construir tool schemas ──────────────────────────────────

    private Map<String, Object> tool(String name, String description,
                                      Map<String, Object> parameters) {
        return Map.of(
            "name",        name,
            "description", description,
            "parameters",  parameters
        );
    }

    private Map<String, Object> props(String paramName, String type, String desc) {
        return Map.of(
            "type", "object",
            "properties", Map.of(
                paramName, Map.of("type", type, "description", desc)
            )
        );
    }
}