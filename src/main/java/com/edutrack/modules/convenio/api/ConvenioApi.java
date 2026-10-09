package com.edutrack.modules.convenio.api;

import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Convenio para los demás módulos (auth, calendario, oferta, reporte, solicitud).
 * Otros módulos no usan ConvenioRepository directamente: así el módulo convenio controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class ConvenioApi {

    private final ConvenioRepository repositorio;

    public List<Convenio> findAll() {
        return repositorio.findAll();
    }

    public List<Convenio> findByEmpresaId(Long empresaId) {
        return repositorio.findByEmpresaId(empresaId);
    }

    public Optional<Convenio> findById(Long id) {
        return repositorio.findById(id);
    }

    public List<Convenio> findConveniosPorVencer(LocalDate hoy, LocalDate limite) {
        return repositorio.findConveniosPorVencer(hoy, limite);
    }
}
