package com.edutrack.modules.incidencia.service;

import java.util.List;
import java.util.regex.Pattern;

/** Qué estaba haciendo el usuario, en palabras, a partir de la petición ("POST /api/horas" → "registrabas horas"). */
final class OperacionesUsuario {

    private record Regla(String metodo, Pattern ruta, String texto) {}

    private static final List<Regla> REGLAS = List.of(
            r("POST",   "/api/horas/revision.*",                 "revisabas horas de un practicante"),
            r("POST",   "/api/horas",                            "registrabas horas"),
            r("PUT",    "/api/horas/.*",                         "corregías un registro de horas"),
            r("DELETE", "/api/horas/.*",                         "eliminabas un registro de horas"),
            r("PATCH",  "/api/solicitudes/\\d+/estado",          "cambiabas el estado de una práctica"),
            r("PATCH",  "/api/solicitudes/\\d+/supervisor",      "asignabas un supervisor"),
            r("POST",   "/api/solicitudes",                      "enviabas una solicitud de práctica"),
            r("POST",   "/api/documentos.*",                     "subías un documento"),
            r("DELETE", "/api/documentos/.*",                    "eliminabas un documento"),
            r("POST",   "/api/cv.*",                             "subías tu CV"),
            r("POST",   "/api/evaluaciones.*",                   "registrabas una evaluación"),
            r("POST",   "/api/conversaciones/.*",                "enviabas un mensaje"),
            r("POST",   "/api/avisos.*",                         "enviabas un aviso"),
            r("POST",   "/api/ofertas/\\d+/postular",            "postulabas a una oferta"),
            r("*",      "/api/ofertas.*",                        "gestionabas una oferta de prácticas"),
            r("*",      "/api/seguimiento/.*",                   "trabajabas en el seguimiento de la práctica"),
            r("*",      "/api/convenios.*",                      "gestionabas un convenio"),
            r("*",      "/api/usuarios.*",                       "actualizabas tu cuenta"),
            r("*",      "/api/privacidad.*",                     "gestionabas tus datos personales"),
            r("GET",    "/api/reportes.*",                       "consultabas reportes")
    );

    private OperacionesUsuario() {}

    private static Regla r(String metodo, String ruta, String texto) {
        return new Regla(metodo, Pattern.compile(ruta), texto);
    }

    /** @param operacion "MÉTODO /ruta" tal como la registra el manejador de errores */
    static String describir(String operacion) {
        if (operacion == null || !operacion.contains(" ")) return "realizabas una operación en EduTrack";
        String metodo = operacion.substring(0, operacion.indexOf(' '));
        String ruta = operacion.substring(operacion.indexOf(' ') + 1);
        for (Regla r : REGLAS) {
            if ((r.metodo().equals("*") || r.metodo().equals(metodo)) && r.ruta().matcher(ruta).matches()) return r.texto();
        }
        return "GET".equals(metodo) ? "consultabas información en EduTrack" : "realizabas una operación en EduTrack";
    }

    /** Una consulta no cambia datos; una escritura que falló se deshizo entera (transacción) */
    static boolean esConsulta(String operacion) {
        return operacion != null && operacion.startsWith("GET ");
    }

    /** Id de la práctica en /api/solicitudes/{id}/estado (para nombrar al estudiante en la incidencia de constancia) */
    static Long solicitudId(String operacion) {
        var m = Pattern.compile("/api/solicitudes/(\\d+)/estado").matcher(operacion == null ? "" : operacion);
        return m.find() ? Long.valueOf(m.group(1)) : null;
    }
}
