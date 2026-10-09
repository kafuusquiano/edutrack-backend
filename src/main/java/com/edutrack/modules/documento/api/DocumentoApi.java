package com.edutrack.modules.documento.api;

import com.edutrack.modules.documento.entity.Documento;
import com.edutrack.modules.documento.repository.DocumentoRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Documento para los demás módulos (comunicacion, privacidad).
 * Otros módulos no usan DocumentoRepository directamente: así el módulo documento controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class DocumentoApi {

    private final DocumentoRepository repositorio;

    public Optional<Documento> findById(Long id) {
        return repositorio.findById(id);
    }

    public List<Documento> findBySolicitudId(Long solicitudId) {
        return repositorio.findBySolicitudId(solicitudId);
    }
}
