package com.edutrack.modules.solicitud.spi;

/**
 * Lo que el módulo solicitud necesita saber de las horas (lo implementa horas: RegistroHorasApi).
 * Existe para que solicitud no dependa de un módulo que depende de él.
 */
public interface ConsultaHorasAprobadas {

    /** Suma de horas APROBADAS de la práctica (0 si no hay) */
    Integer sumHorasAprobadas(Long solicitudId);
}
