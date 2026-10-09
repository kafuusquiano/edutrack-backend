package com.edutrack.shared.incidencias;

import java.time.Instant;
import java.util.Map;

/**
 * Una incidencia acaba de ocurrir. La publica {@link Incidencias} en el hilo donde ocurrió y la procesa el módulo
 * incidencia en segundo plano (registro, agrupación y aviso), así el usuario no espera más de lo normal.
 *
 * @param usuarioEmail usuario de la sesión en la que ocurrió (null si no había sesión)
 * @param operacion    qué se estaba haciendo (p. ej. "POST /api/horas" o "tarea: recordatorios diarios")
 * @param clave        causa, para agrupar repeticiones (tipo + excepción + operación)
 * @param detalle      detalle técnico recortado, para soporte (nunca se muestra al usuario)
 * @param consecutivos fallos seguidos del mismo correo (solo {@link TipoIncidencia#CORREO_NO_ENTREGADO})
 */
public record IncidenciaDetectada(
        String codigo,
        TipoIncidencia tipo,
        Instant ocurridoEn,
        Long institucionId,
        String usuarioEmail,
        String operacion,
        String clave,
        String detalle,
        Map<String, String> datos,
        int consecutivos
) {}
