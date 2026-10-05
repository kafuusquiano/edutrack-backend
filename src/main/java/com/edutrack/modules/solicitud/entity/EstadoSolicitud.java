package com.edutrack.modules.solicitud.entity;
// Enum: PENDIENTE, APROBADA, RECHAZADA, EN_CURSO, FINALIZADA, CANCELADA
public enum EstadoSolicitud {
    PENDIENTE,
    APROBADA,
    RECHAZADA,
    EN_CURSO,
    FINALIZADA,   // solo con las horas requeridas cumplidas
    CANCELADA     // cierre anticipado por el coordinador (sin horas completas)
}
