package com.edutrack.modules.horas.api;

import com.edutrack.modules.horas.entity.EstadoHoras;
import com.edutrack.modules.horas.entity.RegistroHoras;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import java.time.LocalDate;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import com.edutrack.modules.solicitud.spi.ConsultaHorasAprobadas;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado RegistroHoras para los demás módulos (calendario, constancia, privacidad, reporte, seguimiento, solicitud).
 * Otros módulos no usan RegistroHorasRepository directamente: así el módulo horas controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class RegistroHorasApi implements ConsultaHorasAprobadas {

    private final RegistroHorasRepository repositorio;

    public List<RegistroHoras> findByEstadoAndCreadoEnBefore(EstadoHoras estado, java.time.LocalDateTime antes) {
        return repositorio.findByEstadoAndCreadoEnBefore(estado, antes);
    }

    public List<RegistroHoras> findBySolicitudIdOrderByFechaDescIdDesc(Long solicitudId) {
        return repositorio.findBySolicitudIdOrderByFechaDescIdDesc(solicitudId);
    }

    public Integer sumHorasAprobadas(Long solicitudId) {
        return repositorio.sumHorasAprobadas(solicitudId);
    }
}
