package com.edutrack.modules.incidencia.repository;

import com.edutrack.modules.incidencia.entity.EstadoAviso;
import com.edutrack.modules.incidencia.entity.Incidencia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;
import java.util.Optional;

public interface IncidenciaRepository extends JpaRepository<Incidencia, Long> {

    long countByClaveAndOcurridoEnAfter(String clave, LocalDateTime desde);

    /** La que ya avisó de esta causa dentro de la ventana (para agrupar) */
    Optional<Incidencia> findFirstByClaveAndCorreoEstadoAndOcurridoEnAfterOrderByOcurridoEnAsc(
            String clave, EstadoAviso estado, LocalDateTime desde);

    Optional<Incidencia> findByCodigo(String codigo);

    @Modifying
    @Query("DELETE FROM Incidencia i WHERE i.ocurridoEn < :antes")
    int borrarAnteriores(@Param("antes") LocalDateTime antes);
}
