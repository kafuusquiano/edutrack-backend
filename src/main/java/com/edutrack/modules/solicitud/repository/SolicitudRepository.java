package com.edutrack.modules.solicitud.repository;
// Consultas JPA de solicitud
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface SolicitudRepository extends JpaRepository<Solicitud, Long> {
    List<Solicitud> findByEstudianteId(Long estudianteId);
    boolean existsByEstudianteIdAndEstadoIn(Long estudianteId, java.util.Collection<EstadoSolicitud> estados);
    boolean existsByConvenioId(Long convenioId);
    long countByEstudianteIdAndEstado(Long estudianteId, EstadoSolicitud estado);
    boolean existsByEstudianteIdAndEmpresaIdAndEstado(Long estudianteId, Long empresaId, EstadoSolicitud estado);
    boolean existsByEstudianteIdAndOfertaId(Long estudianteId, Long ofertaId);
    long countByOfertaId(Long ofertaId);
    List<Solicitud> findByOfertaIdOrderByCreadoEnDesc(Long ofertaId);
    List<Solicitud> findByEstudianteIdAndEstado(Long estudianteId, EstadoSolicitud estado);
    List<Solicitud> findByEstadoAndFechaFin(EstadoSolicitud estado, java.time.LocalDate fechaFin);
    boolean existsByEmpresaIdAndEstadoIn(Long empresaId, java.util.Collection<EstadoSolicitud> estados);
    List<Solicitud> findByEmpresaId(Long empresaId);
    List<Solicitud> findBySupervisorId(Long supervisorId);
    boolean existsByEstudianteIdAndEmpresaId(Long estudianteId, Long empresaId);
    boolean existsByEstudianteIdAndSupervisorId(Long estudianteId, Long supervisorId);
    List<Solicitud> findByEstado(EstadoSolicitud estado);
    long countByEstado(EstadoSolicitud estado);
}