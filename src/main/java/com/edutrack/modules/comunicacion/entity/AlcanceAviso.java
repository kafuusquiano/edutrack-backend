package com.edutrack.modules.comunicacion.entity;

// A quién llega un aviso (qué valores puede usar cada rol lo decide AvisoService)
public enum AlcanceAviso {
    SELECCION,     // personas elegidas una a una (estudiantes y, según el rol, empresas o supervisores)
    CARRERA,       // todos los estudiantes de una carrera (coordinación)
    INSTITUCION,   // todos los estudiantes de la institución (coordinación)
    PRACTICANTES,  // todos mis practicantes (empresa o supervisor)
    EMPRESAS,      // todas las empresas de la institución (coordinación)
    SUPERVISORES   // supervisores: todos los de la institución (coordinación) o los de mi empresa (empresa)
}
