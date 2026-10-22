package com.edutrack.modules.asistente.service;

import com.edutrack.modules.asistente.entity.AsistenteConfig;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import org.springframework.stereotype.Component;

import java.util.*;

/**
 * Funciones que EduBot puede usar (function calling de Gemini), según el rol del usuario y los permisos que
 * activó en su configuración del asistente.
 */
@Component
public class HerramientasAsistente {

    public List<Map<String, Object>> buildTools(Usuario usuario, AsistenteConfig config) {
        List<Map<String, Object>> declarations = new ArrayList<>();
        Rol rol = usuario.getRol();

        // ── TODOS LOS ROLES ───────────────────────────────────────────────────
        // Búsqueda en Google: no lee datos de EduTrack, por eso no depende de los permisos del asistente
        declarations.add(tool(
                "buscar_en_internet",
                "Busca en Google información general o actual que no está en EduTrack: noticias, fechas, datos "
                + "públicos, definiciones, consejos o cualquier tema de cultura general. No la uses para datos de "
                + "la práctica del usuario (solicitudes, horas, documentos).",
                Map.of("type", "object",
                        "properties", Map.of("consulta", Map.of("type", "string",
                                "description", "Pregunta a buscar, redactada en español")),
                        "required", List.of("consulta"))
        ));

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
}
