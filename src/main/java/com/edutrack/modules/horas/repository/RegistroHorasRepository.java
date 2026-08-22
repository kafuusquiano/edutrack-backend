package com.edutrack.modules.horas.repository;
// Consultas JPA de registros de horas
import com.edutrack.modules.horas.entity.RegistroHoras;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.util.List;

public interface RegistroHorasRepository extends JpaRepository<RegistroHoras, Long> {
    List<RegistroHoras> findBySolicitudId(Long solicitudId);

    @Query("SELECT COALESCE(SUM(r.horas), 0) FROM RegistroHoras r WHERE r.solicitud.id = :solicitudId")
    Integer sumHorasBySolicitudId(Long solicitudId);
}