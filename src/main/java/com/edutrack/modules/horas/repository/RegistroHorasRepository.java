package com.edutrack.modules.horas.repository;
// Consultas JPA de registros de horas
import com.edutrack.modules.horas.entity.EstadoHoras;
import com.edutrack.modules.horas.entity.RegistroHoras;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;

import java.time.LocalDate;
import java.util.Collection;
import java.util.List;

public interface RegistroHorasRepository extends JpaRepository<RegistroHoras, Long> {

    List<RegistroHoras> findBySolicitudIdOrderByFechaDescIdDesc(Long solicitudId);

    /** Solo las aprobadas: son las que cuentan para finalizar, reportes y constancia. */
    @Query("SELECT COALESCE(SUM(r.horas), 0) FROM RegistroHoras r WHERE r.solicitud.id = :solicitudId AND r.estado = com.edutrack.modules.horas.entity.EstadoHoras.APROBADO")
    Integer sumHorasAprobadas(Long solicitudId);

    /** [estado, suma de horas] de una práctica. */
    @Query("SELECT r.estado, COALESCE(SUM(r.horas), 0) FROM RegistroHoras r WHERE r.solicitud.id = :solicitudId GROUP BY r.estado")
    List<Object[]> sumPorEstado(Long solicitudId);

    /** Horas ya registradas ese día (sin contar las rechazadas ni el registro que se edita). */
    @Query("""
            SELECT COALESCE(SUM(r.horas), 0) FROM RegistroHoras r
            WHERE r.solicitud.id = :solicitudId AND r.fecha = :fecha AND r.estado <> com.edutrack.modules.horas.entity.EstadoHoras.RECHAZADO AND r.id <> :excluirId""")
    Integer sumDelDia(Long solicitudId, LocalDate fecha, Long excluirId);

    List<RegistroHoras> findBySolicitudIdInAndEstadoOrderByFechaAsc(Collection<Long> solicitudIds, EstadoHoras estado);

    List<RegistroHoras> findByEstadoAndCreadoEnBefore(EstadoHoras estado, java.time.LocalDateTime antes);
}
