package com.edutrack.modules.seguimiento.api;

import com.edutrack.modules.seguimiento.entity.InformeSemanal;
import com.edutrack.modules.seguimiento.repository.InformeSemanalRepository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado InformeSemanal para los demás módulos (calendario, privacidad, reporte).
 * Otros módulos no usan InformeSemanalRepository directamente: así el módulo seguimiento controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class InformeSemanalApi {

    private final InformeSemanalRepository repositorio;

    public long countBySolicitudId(Long solicitudId) {
        return repositorio.countBySolicitudId(solicitudId);
    }

    public List<InformeSemanal> findBySolicitudIdOrderBySemanaInicioDesc(Long solicitudId) {
        return repositorio.findBySolicitudIdOrderBySemanaInicioDesc(solicitudId);
    }
}
