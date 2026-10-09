package com.edutrack.modules.auditoria.api;

import com.edutrack.modules.auditoria.entity.LogAuditoria;
import com.edutrack.modules.auditoria.repository.LogAuditoriaRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado LogAuditoria para los demás módulos (privacidad).
 * Otros módulos no usan LogAuditoriaRepository directamente: así el módulo auditoria controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class LogAuditoriaApi {

    private final LogAuditoriaRepository repositorio;

    public int anonimizar(String anterior, String nuevo) {
        return repositorio.anonimizar(anterior, nuevo);
    }

    public List<LogAuditoria> findByUsuarioOrderByFechaDesc(String usuario) {
        return repositorio.findByUsuarioOrderByFechaDesc(usuario);
    }
}
