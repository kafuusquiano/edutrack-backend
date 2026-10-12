package com.edutrack.modules.solicitud.api;

import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import java.util.List;
import java.util.Optional;
import com.edutrack.modules.convenio.spi.UsoDeConvenios;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Solicitud para los demás módulos (auth, calendario, comunicacion, constancia, convenio, curriculum, documento, evaluacion, horas, oferta, privacidad, reporte, seguimiento).
 * Otros módulos no usan SolicitudRepository directamente: así el módulo solicitud controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class SolicitudApi implements UsoDeConvenios {

    private final SolicitudRepository repositorio;

    public long countByEstado(EstadoSolicitud estado) {
        return repositorio.countByEstado(estado);
    }

    public long countByOfertaId(Long ofertaId) {
        return repositorio.countByOfertaId(ofertaId);
    }

    public boolean existsByConvenioId(Long convenioId) {
        return repositorio.existsByConvenioId(convenioId);
    }

    public boolean existsByEmpresaIdAndEstadoIn(Long empresaId, java.util.Collection<EstadoSolicitud> estados) {
        return repositorio.existsByEmpresaIdAndEstadoIn(empresaId, estados);
    }

    public boolean existsByEstudianteIdAndEmpresaId(Long estudianteId, Long empresaId) {
        return repositorio.existsByEstudianteIdAndEmpresaId(estudianteId, empresaId);
    }

    public boolean existsByEstudianteIdAndEstadoIn(Long estudianteId, java.util.Collection<EstadoSolicitud> estados) {
        return repositorio.existsByEstudianteIdAndEstadoIn(estudianteId, estados);
    }

    public boolean existsByEstudianteIdAndOfertaId(Long estudianteId, Long ofertaId) {
        return repositorio.existsByEstudianteIdAndOfertaId(estudianteId, ofertaId);
    }

    public boolean existsByEstudianteIdAndSupervisorId(Long estudianteId, Long supervisorId) {
        return repositorio.existsByEstudianteIdAndSupervisorId(estudianteId, supervisorId);
    }

    public List<Solicitud> findAll() {
        return repositorio.findAll();
    }

    public List<Solicitud> findByEmpresaId(Long empresaId) {
        return repositorio.findByEmpresaId(empresaId);
    }

    public List<Solicitud> findByEstado(EstadoSolicitud estado) {
        return repositorio.findByEstado(estado);
    }

    public List<Solicitud> findByEstadoAndFechaFin(EstadoSolicitud estado, java.time.LocalDate fechaFin) {
        return repositorio.findByEstadoAndFechaFin(estado, fechaFin);
    }

    public List<Solicitud> findByEstudianteId(Long estudianteId) {
        return repositorio.findByEstudianteId(estudianteId);
    }

    public Optional<Solicitud> findById(Long id) {
        return repositorio.findById(id);
    }

    public List<Solicitud> findByOfertaIdOrderByCreadoEnDesc(Long ofertaId) {
        return repositorio.findByOfertaIdOrderByCreadoEnDesc(ofertaId);
    }

    public List<Solicitud> findBySupervisorId(Long supervisorId) {
        return repositorio.findBySupervisorId(supervisorId);
    }

    public Solicitud save(Solicitud entidad) {
        return repositorio.save(entidad);
    }

    public List<Solicitud> saveAll(Iterable<Solicitud> entidades) {
        return repositorio.saveAll(entidades);
    }
}
