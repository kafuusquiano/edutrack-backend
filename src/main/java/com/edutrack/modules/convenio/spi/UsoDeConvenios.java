package com.edutrack.modules.convenio.spi;

/** Lo que el módulo convenio necesita saber de las prácticas (lo implementa solicitud: SolicitudApi). */
public interface UsoDeConvenios {

    /** Hay prácticas vinculadas al convenio (entonces no se puede eliminar) */
    boolean existsByConvenioId(Long convenioId);
}
