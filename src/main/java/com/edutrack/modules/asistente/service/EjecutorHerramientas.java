package com.edutrack.modules.asistente.service;

import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.horas.dto.RegistroHorasDTO;
import com.edutrack.modules.horas.service.RegistroHorasService;
import com.edutrack.modules.solicitud.service.SolicitudService;
import com.edutrack.modules.usuario.api.UsuarioApi;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDate;
import java.util.*;

/**
 * Ejecuta la función que pidió Gemini. Cada función vuelve a comprobar el permiso del usuario (no se confía en
 * que el modelo solo pida las declaradas) y devuelve el resultado en JSON.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class EjecutorHerramientas {

    private final SolicitudService     solicitudService;
    private final RegistroHorasService horasService;
    private final UsuarioApi           usuarioApi;
    private final ObjectMapper         objectMapper;
    private final ClienteGemini        gemini;

    public String ejecutarFuncion(String nombre, JsonNode args,
                                   String email, Usuario usuario,
                                   AsistenteConfig config) {
        try {
            return switch (nombre) {

                case "buscar_en_internet" -> {
                    String consulta = args.path("consulta").asString("").strip();
                    if (consulta.isEmpty()) yield error("consulta vacía");
                    if (consulta.length() > 300) consulta = consulta.substring(0, 300);
                    ClienteGemini.Busqueda b = gemini.buscarEnInternet(consulta);
                    if (b.texto() == null) {
                        yield objectMapper.writeValueAsString(Map.of(
                                "resultado", "La búsqueda en internet no está disponible ahora. Responde con tu "
                                        + "conocimiento general, sin volver a buscar, y aclara en una frase que el dato "
                                        + "podría no estar actualizado.",
                                "fuentes", List.of()));
                    }
                    yield objectMapper.writeValueAsString(Map.of("resultado", b.texto(), "fuentes", b.fuentes()));
                }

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
                    dto.setFecha(LocalDate.parse(args.get("fecha").asString()));
                    dto.setHoras(args.get("horas").asInt());
                    dto.setDescripcion(args.get("descripcion").asString());
                    var reg = horasService.registrar(dto);
                    log.info("EduBot: horas registradas");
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
                    String est   = args.get("nuevo_estado").asString();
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
                    for (Usuario u : usuarioApi.findByRol(Rol.ESTUDIANTE)) {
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

    private String error(String mensaje) {
        return "{\"error\": \"" + mensaje + "\"}";
    }
}
