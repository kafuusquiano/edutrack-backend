package com.edutrack.config.modulos;

import org.springframework.boot.context.properties.ConfigurationProperties;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Interruptores de los módulos opcionales (app.modulos.* en application.properties; todos activos por defecto).
 * Un módulo apagado responde 404 en sus endpoints (FiltroModulos) y el frontend lo oculta del menú
 * (GET /api/public/modulos). Los datos no se borran: al volver a encenderlo todo sigue ahí.
 *
 * Límite conocido: las tareas programadas del módulo siguen corriendo (p. ej. recordatorios de ofertas).
 */
@ConfigurationProperties(prefix = "app.modulos")
public record ModulosOpcionales(
        Boolean asistente,   // EduBot (estudiantes)
        Boolean ofertas,     // publicación de ofertas y postulación
        Boolean calendario,
        Boolean mensajes,    // chat por práctica
        Boolean avisos,      // avisos y tareas
        Boolean talento      // directorio de CV para empresas
) {

    /** Rutas de la API de cada módulo */
    static final Map<String, List<String>> RUTAS = Map.of(
            "asistente",  List.of("/api/asistente"),
            "ofertas",    List.of("/api/ofertas"),
            "calendario", List.of("/api/calendario"),
            "mensajes",   List.of("/api/conversaciones"),
            "avisos",     List.of("/api/avisos"),
            "talento",    List.of("/api/cv/talento"));

    /** Estado de cada módulo; si no se configura, está activo */
    public Map<String, Boolean> estado() {
        Map<String, Boolean> m = new LinkedHashMap<>();
        m.put("asistente",  asistente  == null || asistente);
        m.put("ofertas",    ofertas    == null || ofertas);
        m.put("calendario", calendario == null || calendario);
        m.put("mensajes",   mensajes   == null || mensajes);
        m.put("avisos",     avisos     == null || avisos);
        m.put("talento",    talento    == null || talento);
        return m;
    }
}
