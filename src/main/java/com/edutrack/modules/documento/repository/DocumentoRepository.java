package com.edutrack.modules.documento.repository;
// Consultas JPA de documentos
import com.edutrack.modules.documento.entity.Documento;
import org.springframework.data.jpa.repository.JpaRepository;
import java.util.List;

public interface DocumentoRepository extends JpaRepository<Documento, Long> {
    List<Documento> findBySolicitudId(Long solicitudId);
}