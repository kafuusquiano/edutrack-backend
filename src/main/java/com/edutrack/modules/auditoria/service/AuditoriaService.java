package com.edutrack.modules.auditoria.service;


import com.edutrack.modules.auditoria.entity.LogAuditoria;
import com.edutrack.modules.auditoria.dto.LogAuditoriaDTO;
import com.edutrack.modules.auditoria.repository.LogAuditoriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final LogAuditoriaRepository logRepository;

    public List<LogAuditoriaDTO> getAll() {
        return logRepository.findAll().stream().map(LogAuditoriaDTO::de).toList();
    }

    public List<LogAuditoriaDTO> getByUsuario(String usuario) {
        return logRepository.findByUsuarioOrderByFechaDesc(usuario).stream().map(LogAuditoriaDTO::de).toList();
    }

    public List<LogAuditoriaDTO> getByEntidad(String entidad) {
        return logRepository.findByEntidadOrderByFechaDesc(entidad).stream().map(LogAuditoriaDTO::de).toList();
    }

    /** Con la institución explícita (sesiones sin institución en contexto: plataforma, tareas programadas). */
    public void registrarEnInstitucion(String usuario, String accion, String entidad, String detalle, Long institucionId) {
        LogAuditoria log = LogAuditoria.builder()
                .usuario(usuario)
                .accion(accion)
                .entidad(entidad)
                .detalle(detalle)
                .build();
        log.setInstitucionId(institucionId);
        logRepository.save(log);
    }

    public void registrar(String usuario, String accion,
                          String entidad, String detalle, String ip) {
        LogAuditoria log = LogAuditoria.builder()
                .usuario(usuario)
                .accion(accion)
                .entidad(entidad)
                .detalle(detalle)
                .ip(ip)
                .build();
        logRepository.save(log);
    }
}