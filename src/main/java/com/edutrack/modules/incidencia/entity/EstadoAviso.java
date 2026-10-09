package com.edutrack.modules.incidencia.entity;

/** Qué pasó con el aviso de una incidencia */
public enum EstadoAviso {
    /** Correo entregado al servidor de correo */
    ENVIADO,
    /** El correo de la incidencia tampoco se pudo enviar (queda en el log) */
    FALLIDO,
    /** La misma causa ya se avisó dentro de la ventana: se agrupó */
    SUPRIMIDO,
    /** Incidencia operativa que aún no alcanza el umbral de repeticiones */
    BAJO_UMBRAL,
    /** Aviso en la campana de la app (correos no entregados) */
    CAMPANA,
    /** Sin destinatario (sin sesión, o sin INCIDENCIAS_ADMIN_EMAIL configurado) */
    NO_APLICA
}
