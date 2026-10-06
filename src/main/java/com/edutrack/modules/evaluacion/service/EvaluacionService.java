package com.edutrack.modules.evaluacion.service;
// Lógica de evaluación empresa→estudiante y estudiante→empresa
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.modules.constancia.service.ConstanciaService;
import com.edutrack.modules.evaluacion.dto.EvaluacionResponseDTO;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.modules.evaluacion.dto.EvaluacionDTO;
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.security.ControlAcceso;
import com.edutrack.modules.evaluacion.repository.EvaluacionRepository;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;

@Service
@RequiredArgsConstructor
public class EvaluacionService {

    private final EvaluacionRepository evaluacionRepository;
    private final SolicitudRepository  solicitudRepository;
    private final ControlAcceso        controlAcceso;
    private final ConstanciaService    constanciaService;

    private static final List<String> CRITERIOS =
            List.of("puntualidad", "responsabilidad", "trabajoEquipo", "conocimientos", "comunicacion");

    public List<EvaluacionResponseDTO> getBySolicitud(Long solicitudId) {
        controlAcceso.verificarLectura(solicitudRepository.findById(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada")));
        return evaluacionRepository.findBySolicitudId(solicitudId).stream().map(EvaluacionResponseDTO::de).toList();
    }

    public EvaluacionResponseDTO create(EvaluacionDTO dto) {
        Solicitud solicitud = solicitudRepository.findById(dto.getSolicitudId())
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));

        // Cada evaluación la emite la parte evaluadora: empresa (o su supervisor asignado) → estudiante, estudiante → empresa
        if (dto.getTipo() == TipoEvaluacion.EMPRESA_A_ESTUDIANTE) {
            controlAcceso.verificarParteEmpresaDe(solicitud);
        } else {
            controlAcceso.verificarEstudianteDe(solicitud);
        }
        if (solicitud.getEstado() != EstadoSolicitud.FINALIZADA) {
            throw new BadRequestException("Solo se puede evaluar una práctica finalizada");
        }

        // Verificar que no exista ya una evaluación del mismo tipo
        evaluacionRepository.findBySolicitudIdAndTipo(dto.getSolicitudId(), dto.getTipo())
                .ifPresent(e -> { throw new BadRequestException("Ya existe una evaluación de este tipo para esta solicitud"); });

        Map<String, Integer> p = dto.getPuntajes();
        for (String criterio : CRITERIOS) {
            Integer valor = p.get(criterio);
            if (valor == null || valor < 1 || valor > 5) {
                throw new BadRequestException("Califica todos los criterios con una nota de 1 a 5");
            }
        }
        if (dto.getRecomendaria() != null && (dto.getRecomendaria() < 0 || dto.getRecomendaria() > 10)) {
            throw new BadRequestException("La recomendación va de 0 a 10");
        }
        if (dto.getComentario() != null && dto.getComentario().length() > 1000) {
            throw new BadRequestException("El comentario no puede superar 1000 caracteres");
        }

        Evaluacion evaluacion = Evaluacion.builder()
                .solicitud(solicitud)
                .tipo(dto.getTipo())
                .puntualidad(    p.getOrDefault("puntualidad",     0))
                .responsabilidad(p.getOrDefault("responsabilidad", 0))
                .trabajoEquipo(  p.getOrDefault("trabajoEquipo",   0))  // camelCase — coincide con el frontend
                .conocimientos(  p.getOrDefault("conocimientos",   0))
                .comunicacion(   p.getOrDefault("comunicacion",    0))
                .comentario(dto.getComentario())
                .recomendaria(dto.getRecomendaria())
                .build();

        Evaluacion saved = evaluacionRepository.save(evaluacion);
        // La nota de la empresa aparece en la constancia del estudiante
        if (dto.getTipo() == TipoEvaluacion.EMPRESA_A_ESTUDIANTE) constanciaService.actualizarEvaluacion(solicitud.getId());

        // Marcar solicitud como evaluada si ambas evaluaciones existen
        List<Evaluacion> evaluaciones = evaluacionRepository.findBySolicitudId(dto.getSolicitudId());
        boolean estudianteEvaluo = evaluaciones.stream()
            .anyMatch(e -> e.getTipo().name().equals("ESTUDIANTE_A_EMPRESA"));
        if (estudianteEvaluo) {
            solicitud.setEvaluada(true);
            solicitudRepository.save(solicitud);
        }

        return EvaluacionResponseDTO.de(saved);
    }
}