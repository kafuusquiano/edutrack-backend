package com.edutrack.modules.curriculum.repository;
// Consultas JPA de CV
import com.edutrack.modules.curriculum.entity.Curriculum;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;
import java.util.Optional;

public interface CurriculumRepository extends JpaRepository<Curriculum, Long> {
    Optional<Curriculum> findByUsuarioId(Long usuarioId);
    boolean existsByUsuarioId(Long usuarioId);
    List<Curriculum> findByVisibleEmpresasTrueOrderBySubidoEnDesc();
}
