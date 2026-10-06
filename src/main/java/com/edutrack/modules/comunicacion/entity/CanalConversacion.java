package com.edutrack.modules.comunicacion.entity;

// Cada práctica tiene dos conversaciones separadas: la empresa no lee lo que el estudiante habla con coordinación
public enum CanalConversacion {
    COORDINACION,  // estudiante + coordinadores y administradores de la institución
    EMPRESA        // estudiante + administrador de la empresa + supervisor asignado
}
