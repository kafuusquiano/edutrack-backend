package com.edutrack.modules.solicitud.service;

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.empresa.repository.EmpresaRepository;
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import com.edutrack.modules.evaluacion.repository.EvaluacionRepository;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.dto.SolicitudDTO;
import com.edutrack.modules.solicitud.dto.SolicitudRequestDTO;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.ControlAcceso;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class SolicitudService {

    private final SolicitudRepository solicitudRepository;
    private final UsuarioRepository usuarioRepository;
    private final EmpresaRepository empresaRepository;
    private final ConvenioRepository convenioRepository;
    private final NotificacionService notificacionService;
    private final RegistroHorasRepository registroHorasRepository;
    private final InstitucionService institucionService;
    private final ControlAcceso controlAcceso;
    private final EvaluacionRepository evaluacionRepository;

    public List<SolicitudDTO> getAll() {
        // También lo invoca EduBot directamente: se valida aquí además de en el controller
        if (!controlAcceso.esRol(Rol.COORDINADOR)) {
            throw new UnauthorizedException("Solo el coordinador puede ver todas las solicitudes");
        }
        return solicitudRepository.findAll().stream().map(this::toDTO).collect(Collectors.toList());
    }

    /** Solicitudes del usuario según su rol: estudiante = las suyas, empresa = las de su empresa. */
    public List<SolicitudDTO> getMisSolicitudes(String email) {
        Usuario u = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        return switch (u.getRol()) {
            case ESTUDIANTE  -> solicitudRepository.findByEstudianteId(u.getId())
                    .stream().map(this::toDTO).collect(Collectors.toList());
            case EMPRESA     -> getByEmpresa(email);
            case COORDINADOR -> getAll();
        };
    }

    public List<SolicitudDTO> getByEmpresa(String email) {
        Usuario u = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        var empresa = empresaRepository.findByUsuarioId(u.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Empresa no encontrada"));
        return solicitudRepository.findByEmpresaId(empresa.getId())
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    public SolicitudDTO create(SolicitudRequestDTO dto, String email) {
        Usuario estudiante = usuarioRepository.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        if (estudiante.getRol() != Rol.ESTUDIANTE) {
            throw new UnauthorizedException("Solo los estudiantes pueden crear solicitudes");
        }
        var convenio = convenioRepository.findById(dto.getConvenioId())
                .orElseThrow(() -> new ResourceNotFoundException("Convenio no encontrado"));
        if (!Boolean.TRUE.equals(convenio.getActivo())) {
            throw new BadRequestException("El convenio no está activo");
        }
        Solicitud solicitud = Solicitud.builder()
                .estudiante(estudiante)
                .empresa(convenio.getEmpresa())
                .convenio(convenio)
                .fechaInicio(dto.getFechaInicio())
                .fechaFin(dto.getFechaFin())
                .descripcion(dto.getDescripcion())
                .estado(EstadoSolicitud.PENDIENTE)
                .evaluada(false)
                .build();
        return toDTO(solicitudRepository.save(solicitud));
    }

    /**
     * Transiciones permitidas por rol:
     *   COORDINADOR: PENDIENTE → APROBADA | RECHAZADA;  APROBADA | EN_CURSO → CANCELADA
     *   EMPRESA (la de la solicitud): APROBADA → EN_CURSO | RECHAZADA;  EN_CURSO → FINALIZADA
     * FINALIZADA exige las horas requeridas de la institución; el cierre anticipado es CANCELADA.
     */
    public SolicitudDTO updateEstado(Long id, Map<String, String> body, String email) {
        Solicitud solicitud = solicitudRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));

        EstadoSolicitud nuevoEstado;
        try {
            nuevoEstado = EstadoSolicitud.valueOf(body.get("estado"));
        } catch (IllegalArgumentException | NullPointerException e) {
            throw new BadRequestException("Estado inválido: " + body.get("estado"));
        }
        EstadoSolicitud actual = solicitud.getEstado();

        Usuario u = controlAcceso.actual();
        boolean permitida = switch (u.getRol()) {
            case COORDINADOR ->
                    (actual == EstadoSolicitud.PENDIENTE
                            && (nuevoEstado == EstadoSolicitud.APROBADA || nuevoEstado == EstadoSolicitud.RECHAZADA))
                    || ((actual == EstadoSolicitud.APROBADA || actual == EstadoSolicitud.EN_CURSO)
                            && nuevoEstado == EstadoSolicitud.CANCELADA);
            case EMPRESA -> {
                controlAcceso.verificarEmpresaDe(solicitud);
                yield (actual == EstadoSolicitud.APROBADA
                            && (nuevoEstado == EstadoSolicitud.EN_CURSO || nuevoEstado == EstadoSolicitud.RECHAZADA))
                        || (actual == EstadoSolicitud.EN_CURSO && nuevoEstado == EstadoSolicitud.FINALIZADA);
            }
            case ESTUDIANTE -> throw new UnauthorizedException("Los estudiantes no pueden cambiar el estado");
        };
        if (!permitida) {
            throw new BadRequestException("No se puede pasar de " + actual + " a " + nuevoEstado);
        }

        // Solo se FINALIZA con las horas requeridas de la institución
        if (nuevoEstado == EstadoSolicitud.FINALIZADA) {
            int horasRequeridas  = institucionService.getHorasRequeridas(solicitud.getInstitucionId());
            int horasRegistradas = registroHorasRepository.sumHorasBySolicitudId(solicitud.getId());
            if (horasRegistradas < horasRequeridas) {
                throw new BadRequestException(
                        "No se puede finalizar la práctica: el estudiante tiene "
                        + horasRegistradas + " de " + horasRequeridas + " horas requeridas.");
            }
        }

        solicitud.setEstado(nuevoEstado);
        Solicitud saved = solicitudRepository.save(solicitud);
        notificacionService.notificarCambioEstado(saved);
        return toDTO(saved);
    }

    private SolicitudDTO toDTO(Solicitud s) {
        // "evaluada" y el puntaje se refieren a la evaluación de quien consulta:
        // el estudiante ve la suya sobre la empresa; la empresa, la suya sobre el practicante
        Boolean evaluada = s.getEvaluada();
        Double puntajePromedio = null;
        TipoEvaluacion propia = switch (controlAcceso.rolActualONull()) {
            case ESTUDIANTE -> TipoEvaluacion.ESTUDIANTE_A_EMPRESA;
            case EMPRESA    -> TipoEvaluacion.EMPRESA_A_ESTUDIANTE;
            case null, default -> null;
        };
        if (propia != null && s.getEstado() == EstadoSolicitud.FINALIZADA) {
            var evaluacion = evaluacionRepository.findBySolicitudIdAndTipo(s.getId(), propia);
            evaluada = evaluacion.isPresent();
            puntajePromedio = evaluacion.map(Evaluacion::getPuntajePromedio).orElse(null);
        }

        return SolicitudDTO.builder()
                .id(s.getId())
                .estado(s.getEstado())
                .fechaInicio(s.getFechaInicio())
                .fechaFin(s.getFechaFin())
                .descripcion(s.getDescripcion())
                .evaluada(evaluada)
                .puntajePromedio(puntajePromedio)
                .estudiante(s.getEstudiante() == null ? null : SolicitudDTO.EstudianteInfo.builder()
                        .id(s.getEstudiante().getId())
                        .nombre(s.getEstudiante().getNombre())
                        .email(s.getEstudiante().getEmail())
                        .carrera(s.getEstudiante().getCarrera())
                        .build())
                .empresa(s.getEmpresa() == null ? null : SolicitudDTO.EmpresaInfo.builder()
                        .id(s.getEmpresa().getId())
                        .nombre(s.getEmpresa().getNombre())
                        .build())
                .build();
    }
}