package com.edutrack.modules.auditoria.repository;
// Consultas JPA de logs de auditoría
import com.edutrack.modules.auditoria.entity.LogAuditoria;
import org.springframework.data.jpa.repository.JpaRepository;

public interface LogAuditoriaRepository extends JpaRepository<LogAuditoria, Long> {}