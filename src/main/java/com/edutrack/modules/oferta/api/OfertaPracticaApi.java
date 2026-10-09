package com.edutrack.modules.oferta.api;

import com.edutrack.modules.oferta.entity.OfertaPractica;
import com.edutrack.modules.oferta.repository.OfertaPracticaRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado OfertaPractica para los demás módulos (calendario).
 * Otros módulos no usan OfertaPracticaRepository directamente: así el módulo oferta controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class OfertaPracticaApi {

    private final OfertaPracticaRepository repositorio;

    public List<OfertaPractica> findByEmpresaIdOrderByCreadoEnDesc(Long empresaId) {
        return repositorio.findByEmpresaIdOrderByCreadoEnDesc(empresaId);
    }

    public List<OfertaPractica> findByEstadoAndCierrePostulacionBetween(OfertaPractica.Estado estado, LocalDate desde, LocalDate hasta) {
        return repositorio.findByEstadoAndCierrePostulacionBetween(estado, desde, hasta);
    }

    public List<OfertaPractica> findByEstadoAndCierrePostulacionGreaterThanEqualOrderByCreadoEnDesc(OfertaPractica.Estado estado, LocalDate desde) {
        return repositorio.findByEstadoAndCierrePostulacionGreaterThanEqualOrderByCreadoEnDesc(estado, desde);
    }

    public List<OfertaPractica> saveAll(Iterable<OfertaPractica> entidades) {
        return repositorio.saveAll(entidades);
    }
}
