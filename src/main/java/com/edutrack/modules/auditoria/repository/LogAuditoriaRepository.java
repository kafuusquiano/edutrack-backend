package com.edutrack.modules.auditoria.repository;
// Consultas JPA de logs de auditoría
import com.edutrack.modules.auditoria.entity.LogAuditoria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LogAuditoriaRepository extends JpaRepository<LogAuditoria, Long> {
    List<LogAuditoria> findByUsuarioOrderByFechaDesc(String usuario);
    List<LogAuditoria> findByEntidadOrderByFechaDesc(String entidad);
}