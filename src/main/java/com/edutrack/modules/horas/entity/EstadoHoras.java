package com.edutrack.modules.horas.entity;

// Solo las horas APROBADAS cuentan para finalizar la práctica y para la constancia
public enum EstadoHoras {
    PENDIENTE,   // registradas por el estudiante, esperan revisión
    APROBADO,    // validadas por la empresa, el supervisor o la coordinación
    RECHAZADO    // con comentario: el estudiante puede corregirlas y volver a enviarlas
}
