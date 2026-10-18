package com.edutrack.modules.empresa.repository;
// Consultas JPA de empresa
import com.edutrack.modules.empresa.entity.Empresa;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface EmpresaRepository extends JpaRepository<Empresa, Long> {
    List<Empresa> findByActivaTrue();
    boolean existsByRuc(String ruc);
}