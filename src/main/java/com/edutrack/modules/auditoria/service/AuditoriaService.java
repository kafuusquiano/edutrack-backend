package com.edutrack.modules.auditoria.service;


import com.edutrack.modules.auditoria.entity.LogAuditoria;
import com.edutrack.modules.auditoria.repository.LogAuditoriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
@RequiredArgsConstructor
public class AuditoriaService {

    private final LogAuditoriaRepository logRepository;

    public List<LogAuditoria> getAll() {
        return logRepository.findAll();
    }

    public List<LogAuditoria> getByUsuario(String usuario) {
        return logRepository.findByUsuarioOrderByFechaDesc(usuario);
    }

    public List<LogAuditoria> getByEntidad(String entidad) {
        return logRepository.findByEntidadOrderByFechaDesc(entidad);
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