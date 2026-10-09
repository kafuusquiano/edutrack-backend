package com.edutrack.modules.empresa.api;

import com.edutrack.modules.empresa.entity.Empresa;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado Empresa para los demás módulos (auth, convenio, solicitud).
 * Otros módulos no usan EmpresaRepository directamente: así el módulo empresa controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class EmpresaApi {

    private final EmpresaRepository repositorio;

    public void delete(Empresa entidad) {
        repositorio.delete(entidad);
    }

    public Optional<Empresa> findById(Long id) {
        return repositorio.findById(id);
    }

    public void flush() {
        repositorio.flush();
    }

    public Empresa save(Empresa entidad) {
        return repositorio.save(entidad);
    }
}
