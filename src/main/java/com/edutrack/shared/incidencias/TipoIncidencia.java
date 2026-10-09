package com.edutrack.shared.incidencias;

/**
 * Incidencias que se registran y notifican (acordadas con el dueño del producto, octubre 2026).
 *
 * <ul>
 *   <li>Las <b>de usuario</b> avisan por correo a quien hizo la operación; la misma incidencia (usuario + causa)
 *       dentro de {@code ventanaMinutos} no envía otro correo.</li>
 *   <li>Las <b>operativas</b> avisan al dueño de la plataforma (INCIDENCIAS_ADMIN_EMAIL) cuando ocurren
 *       {@code umbral} o más veces en {@code ventanaMinutos}; mientras dura la ventana no se repite el correo.</li>
 *   <li>{@link #CORREO_NO_ENTREGADO} avisa en la campana a quien originó el correo (si falla el envío de correos,
 *       otro correo también fallaría).</li>
 * </ul>
 * No son incidencias las respuestas normales: datos inválidos, falta de permisos, no encontrado o límites de intentos.
 */
public enum TipoIncidencia {

    ERROR_INESPERADO(false, 30, 1, "Error inesperado en una operación"),
    CONSTANCIA_NO_EMITIDA(false, 30, 1, "No se pudo emitir la constancia al finalizar una práctica"),
    CORREO_NO_ENTREGADO(false, 30, 1, "Correo importante no entregado"),
    EDUBOT_NO_DISPONIBLE(true, 15, 5, "EduBot no disponible"),
    TAREA_PROGRAMADA_FALLIDA(true, 15, 1, "Tarea programada fallida"),
    ARCHIVO_NO_ELIMINADO(true, 15, 1, "Archivo no eliminado del almacenamiento (Cloudinary)"),
    LOGIN_GOOGLE_FALLIDO(true, 10, 3, "Fallo del sistema en el inicio de sesión con Google");

    /** Se notifica al dueño de la plataforma y no al usuario */
    public final boolean operativa;
    /** Ventana para agrupar repeticiones de la misma causa */
    public final int ventanaMinutos;
    /** Repeticiones dentro de la ventana necesarias para notificar (solo operativas) */
    public final int umbral;
    public final String descripcion;

    TipoIncidencia(boolean operativa, int ventanaMinutos, int umbral, String descripcion) {
        this.operativa = operativa;
        this.ventanaMinutos = ventanaMinutos;
        this.umbral = umbral;
        this.descripcion = descripcion;
    }
}
