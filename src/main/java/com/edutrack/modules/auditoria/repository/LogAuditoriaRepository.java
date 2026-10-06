package com.edutrack.modules.auditoria.repository;
// Consultas JPA de logs de auditoría
import com.edutrack.modules.auditoria.entity.LogAuditoria;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface LogAuditoriaRepository extends JpaRepository<LogAuditoria, Long> {
    List<LogAuditoria> findByUsuarioOrderByFechaDesc(String usuario);

    /** Al eliminar una cuenta, su email deja de figurar en el registro de actividad. */
    @org.springframework.data.jpa.repository.Modifying
    @org.springframework.data.jpa.repository.Query("update LogAuditoria l set l.usuario = :nuevo where l.usuario = :anterior")
    int anonimizar(String anterior, String nuevo);
    List<LogAuditoria> findByEntidadOrderByFechaDesc(String entidad);
}