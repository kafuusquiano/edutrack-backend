package com.edutrack.modules.asistente.service;

import com.edutrack.modules.asistente.dto.ChatRequest;
import com.edutrack.modules.asistente.dto.ChatResponse;
import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.horas.dto.RegistroHorasDTO;
import com.edutrack.modules.horas.service.RegistroHorasService;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.service.SolicitudService;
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
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
@Slf4j
public class AsistenteService {

    @Value("${gemini.api.key}")
    private String geminiApiKey;

    private final SolicitudService   solicitudService;
    private final RegistroHorasService horasService;
    private final UsuarioRepository  usuarioRepository;
    private final ObjectMapper       objectMapper;
    private final AsistenteConfigService configService;

    private static final String GEMINI_URL =
    "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent?key=";

    public ChatResponse chat(ChatRequest request, String email) {
        try {
            Usuario usuario = usuarioRepository.findByEmail(email)
                    .orElseThrow(() -> new RuntimeException("Usuario no encontrado"));

            // Contexto del usuario para el system prompt
            String contexto = buildContexto(usuario, email);

            // Armar el cuerpo de la request a Gemini
            String body = buildGeminiBody(contexto, request);

            // Llamar a Gemini
            HttpClient client = HttpClient.newHttpClient();
            HttpRequest httpRequest = HttpRequest.newBuilder()
                    .uri(URI.create(GEMINI_URL + geminiApiKey))
                    .header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body))
                    .build();

            HttpResponse<String> httpResponse =
                    client.send(httpRequest, HttpResponse.BodyHandlers.ofString());

            String respuestaTexto = extraerTexto(httpResponse.body());

            // Detectar si Gemini quiere ejecutar una acción
            String accionEjecutada = null;
            if (respuestaTexto.contains("[ACCION:")) {
                accionEjecutada = ejecutarAccion(respuestaTexto, email, usuario);
                // Limpiar el tag de acción del texto final
                respuestaTexto = respuestaTexto.replaceAll("\\[ACCION:[^\\]]*\\]", "").trim();
            }

            return ChatResponse.builder()
                    .respuesta(respuestaTexto)
                    .accionEjecutada(accionEjecutada)
                    .build();

        } catch (Exception e) {
            log.error("Error en AsistenteService: {}", e.getMessage());
            return ChatResponse.builder()
                    .respuesta("Lo siento, tuve un problema al procesar tu mensaje. Intenta de nuevo.")
                    .build();
        }
    }

    // ─── Construcción del contexto ────────────────────────────────────────────
private String buildContexto(Usuario usuario, String email) {
    AsistenteConfig config = configService.getOrCreate(email);

    String solicitudesInfo = "";
    if (Boolean.TRUE.equals(config.getPuedeVerSolicitudes())) {
        try {
            var solicitudes = solicitudService.getMisSolicitudes(email);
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
        } catch (Exception e) {
            solicitudesInfo = "No disponible";
        }
    }

    // Capacidades según permisos
    StringBuilder capacidades = new StringBuilder();
    capacidades.append("Puedes ayudar al usuario con:\n");
    if (Boolean.TRUE.equals(config.getPuedeVerSolicitudes()))
        capacidades.append("- Consultar sus solicitudes y su estado\n");
    if (Boolean.TRUE.equals(config.getPuedeVerHoras()))
        capacidades.append("- Ver sus horas registradas\n");
    if (Boolean.TRUE.equals(config.getPuedeVerDocumentos()))
        capacidades.append("- Consultar sus documentos subidos\n");
    if (Boolean.TRUE.equals(config.getPuedeCrearRegistros()))
        capacidades.append("- Registrar horas de práctica — cuando el usuario quiera registrar horas, incluye: [ACCION:REGISTRAR_HORAS|solicitudId|fecha|horas|descripcion]\n");
    if (Boolean.TRUE.equals(config.getPuedeCambiarEstados()))
        capacidades.append("- Cambiar estado de solicitudes — incluye: [ACCION:CAMBIAR_ESTADO|solicitudId|nuevoEstado]\n");
    capacidades.append("- Responder preguntas sobre el sistema EduTrack\n");

    return String.format("""
        Eres EduBot, el asistente virtual de EduTrack, plataforma de gestión de prácticas preprofesionales de la UTP.
        
        USUARIO ACTUAL:
        - Nombre: %s
        - Email: %s
        - Rol: %s
        - Carrera: %s
        - Fecha actual: %s
        
        SOLICITUDES DEL USUARIO:
        %s
        
        CAPACIDADES HABILITADAS POR EL USUARIO:
        %s
        
        REGLAS:
        - Responde siempre en español, de forma amigable y concisa
        - Si el usuario pide algo que no tienes habilitado, dile amablemente que ese permiso está desactivado en su configuración
        - Solo ejecuta acciones cuando tengas TODOS los datos necesarios
        - Nunca inventes datos que no tienes
        - Tienes capacidad de voz: puedes escuchar al usuario mediante micrófono y responder con síntesis de voz. Si el usuario pregunta si puedes hablar, responde que SÍ, que puede activar el modo voz con el botón de micrófono 🎙 en el chat.
        """,
        usuario.getNombre(), email, usuario.getRol(),
        usuario.getCarrera() != null ? usuario.getCarrera() : "No especificada",
        LocalDate.now(),
        solicitudesInfo.isEmpty() ? "Sin solicitudes o permiso desactivado" : solicitudesInfo,
        capacidades.toString()
    );
}

    // ─── Construcción del body para Gemini ───────────────────────────────────

    private String buildGeminiBody(String systemPrompt, ChatRequest request) throws Exception {
        List<Map<String, Object>> contents = new ArrayList<>();

        // System prompt como primer mensaje del modelo
        contents.add(Map.of(
            "role", "user",
            "parts", List.of(Map.of("text", systemPrompt))
        ));
        contents.add(Map.of(
            "role", "model",
            "parts", List.of(Map.of("text", "Entendido. Soy EduBot y estoy listo para ayudarte."))
        ));

        // Historial previo
        if (request.getHistorial() != null) {
            for (var msg : request.getHistorial()) {
                contents.add(Map.of(
                    "role", msg.getRol(),
                    "parts", List.of(Map.of("text", msg.getTexto()))
                ));
            }
        }

        // Mensaje actual del usuario
        contents.add(Map.of(
            "role", "user",
            "parts", List.of(Map.of("text", request.getMensaje()))
        ));

        Map<String, Object> body = Map.of(
            "contents", contents,
            "generationConfig", Map.of(
                "temperature", 0.7,
                "maxOutputTokens", 1024
            )
        );

        return objectMapper.writeValueAsString(body);
    }

    // ─── Extraer texto de la respuesta de Gemini ─────────────────────────────

    private String extraerTexto(String jsonResponse) throws Exception {
        JsonNode root = objectMapper.readTree(jsonResponse);
        JsonNode candidates = root.path("candidates");
        if (candidates.isArray() && candidates.size() > 0) {
            JsonNode parts = candidates.get(0).path("content").path("parts");
            if (parts.isArray() && parts.size() > 0) {
                return parts.get(0).path("text").asText();
            }
        }
        // Si hay error en la respuesta de Gemini
        JsonNode error = root.path("error");
        if (!error.isMissingNode()) {
            log.error("Error de Gemini: {}", error.path("message").asText());
        }
        return "No pude procesar tu solicitud en este momento.";
    }

    // ─── Ejecutar acción detectada ────────────────────────────────────────────

    private String ejecutarAccion(String texto, String email, Usuario usuario) {
        try {
            // Extraer el tag [ACCION:...]
            int start = texto.indexOf("[ACCION:") + 8;
            int end   = texto.indexOf("]", start);
            String accionRaw = texto.substring(start, end);
            String[] partes  = accionRaw.split("\\|");
            String tipoAccion = partes[0];

            switch (tipoAccion) {
                case "REGISTRAR_HORAS" -> {
                    // [ACCION:REGISTRAR_HORAS|solicitudId|fecha|horas|descripcion]
                    if (partes.length < 5) return null;
                    RegistroHorasDTO dto = new RegistroHorasDTO();
                    dto.setSolicitudId(Long.parseLong(partes[1].trim()));
                    dto.setFecha(LocalDate.parse(partes[2].trim()));
                    dto.setHoras(Integer.parseInt(partes[3].trim()));
                    dto.setDescripcion(partes[4].trim());
                    horasService.registrar(dto);
                    log.info("EduBot: Horas registradas para usuario {}", email);
                    return "REGISTRAR_HORAS";
                }
                case "CAMBIAR_ESTADO" -> {
                    // [ACCION:CAMBIAR_ESTADO|solicitudId|nuevoEstado]
                    if (partes.length < 3) return null;
                    if (usuario.getRol().name().equals("COORDINADOR")) {
                        Long solicitudId = Long.parseLong(partes[1].trim());
                        solicitudService.updateEstado(
                            solicitudId,
                            Map.of("estado", partes[2].trim()),
                            email
                        );
                        log.info("EduBot: Estado cambiado para solicitud {}", solicitudId);
                        return "CAMBIAR_ESTADO";
                    }
                    return null;
                }
                default -> { return null; }
            }
        } catch (Exception e) {
            log.warn("EduBot: No se pudo ejecutar acción: {}", e.getMessage());
            return null;
        }
    }
}