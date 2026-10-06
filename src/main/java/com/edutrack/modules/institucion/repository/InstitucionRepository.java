package com.edutrack.modules.institucion.repository;
// Consultas JPA de institución
import com.edutrack.modules.institucion.entity.Institucion;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface InstitucionRepository extends JpaRepository<Institucion, Long> {
    Optional<Institucion> findByCodigoIgnoreCase(String codigo);
    List<Institucion> findByActivaTrue();
    List<Institucion> findByActivaTrueAndEsPlataformaFalse();
    List<Institucion> findByEsPlataformaFalseOrderByCreadoEnDesc();
    Optional<Institucion> findFirstByEsPlataformaTrue();
    boolean existsByCodigoIgnoreCase(String codigo);
}
