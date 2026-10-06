package com.edutrack.modules.comunicacion.entity;

// A quién llega un aviso (qué valores puede usar cada rol lo decide AvisoService)
public enum AlcanceAviso {
    SELECCION,     // estudiantes elegidos uno a uno
    CARRERA,       // todos los estudiantes de una carrera (coordinación)
    INSTITUCION,   // todos los estudiantes de la institución (coordinación)
    PRACTICANTES   // todos mis practicantes (empresa o supervisor)
}
