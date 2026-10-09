package com.edutrack.modules.institucion.service;
// Lógica de negocio de instituciones (clientes de la plataforma)
import com.edutrack.shared.exception.BadRequestException;
import org.springframework.transaction.annotation.Transactional;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.repository.InstitucionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.List;

// Cada operación es atómica: si un paso falla (p. ej. al emitir la constancia o notificar),
// no quedan cambios a medias en la base de datos
@Transactional
@Service
@RequiredArgsConstructor
public class InstitucionService {

    private final InstitucionRepository institucionRepository;

    // Institución asignada cuando el usuario no indica código. Vacío = código obligatorio.
    @Value("${app.institucion.codigo-por-defecto:}")
    private String codigoPorDefecto;

    public Institucion getById(Long id) {
        return institucionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Institución no encontrada"));
    }

    /** Instituciones clientes activas (para las tareas programadas; sin la interna de la plataforma). */
    public List<Institucion> getActivas() {
        return institucionRepository.findByActivaTrueAndEsPlataformaFalse();
    }

    /** Resuelve la institución en el registro: por código, o la de por defecto si no se indicó. */
    public Institucion resolverParaRegistro(String codigo) {
        String buscado = (codigo == null || codigo.isBlank()) ? codigoPorDefecto : codigo.trim();
        if (buscado == null || buscado.isBlank()) {
            throw new BadRequestException("El código de institución es obligatorio");
        }
        Institucion institucion = institucionRepository.findByCodigoIgnoreCase(buscado)
                .filter(i -> !Boolean.TRUE.equals(i.getEsPlataforma()))
                .orElseThrow(() -> new BadRequestException("Código de institución inválido"));
        if (!Boolean.TRUE.equals(institucion.getActiva())) {
            throw new BadRequestException("La institución no está activa");
        }
        return institucion;
    }

    public Institucion actualizar(Long id, String nombre, int horasRequeridas) {
        Institucion institucion = getById(id);
        institucion.setNombre(nombre.trim());
        institucion.setHorasRequeridas(horasRequeridas);
        return institucionRepository.save(institucion);
    }

    public int getHorasRequeridas(Long institucionId) {
        return getById(institucionId).getHorasRequeridas();
    }
}
