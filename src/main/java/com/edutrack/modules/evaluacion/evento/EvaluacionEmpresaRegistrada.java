package com.edutrack.modules.evaluacion.evento;

/**
 * La empresa registró su evaluación del practicante. Lo escucha constancia para mostrar la nota.
 * Oyentes síncronos, dentro de la misma transacción (ver PracticaFinalizada).
 */
public record EvaluacionEmpresaRegistrada(Long solicitudId) {}
