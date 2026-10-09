package com.edutrack.modules.comunicacion.api;

import com.edutrack.modules.comunicacion.entity.AvisoDestinatario;
import com.edutrack.modules.comunicacion.repository.AvisoDestinatarioRepository;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * API pública del agregado AvisoDestinatario para los demás módulos (calendario, privacidad).
 * Otros módulos no usan AvisoDestinatarioRepository directamente: así el módulo comunicacion controla sus datos y sus consultas.
 * Cada método delega 1:1 en el repositorio y se une a la transacción de quien llama.
 */
@Component
@RequiredArgsConstructor
public class AvisoDestinatarioApi {

    private final AvisoDestinatarioRepository repositorio;

    public List<AvisoDestinatario> findByAvisoFechaLimiteAndCompletadoEnIsNullAndAvisoRequiereAccionTrue(java.time.LocalDate fecha) {
        return repositorio.findByAvisoFechaLimiteAndCompletadoEnIsNullAndAvisoRequiereAccionTrue(fecha);
    }

    public List<AvisoDestinatario> findByUsuarioIdOrderByAvisoCreadoEnDesc(Long usuarioId) {
        return repositorio.findByUsuarioIdOrderByAvisoCreadoEnDesc(usuarioId);
    }
}
