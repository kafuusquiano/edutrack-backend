package com.edutrack.modules.convenio.repository;
// Consultas JPA de convenio
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import java.time.LocalDate;
import java.util.List;

public interface ConvenioRepository extends JpaRepository<Convenio, Long> {
    List<Convenio> findByEmpresaId(Long empresaId);
    List<Convenio> findByEstado(EstadoConvenio estado);
    List<Convenio> findByActivoTrue();

    @Query("SELECT c FROM Convenio c WHERE c.fechaFin BETWEEN :hoy AND :limite")
    List<Convenio> findConveniosPorVencer(LocalDate hoy, LocalDate limite);
}