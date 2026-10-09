package com.edutrack.modules.solicitud.evento;

import com.edutrack.modules.solicitud.entity.Solicitud;

/**
 * La práctica pasó a FINALIZADA. Lo escucha constancia para emitir la constancia.
 * Se publica con ApplicationEventPublisher y los oyentes son @EventListener síncronos: corren dentro de la
 * misma transacción, así que si un oyente falla se deshace también el cambio de estado (igual que antes,
 * cuando solicitud llamaba directamente a ConstanciaService).
 */
public record PracticaFinalizada(Solicitud solicitud) {}
