package com.edutrack.modules.solicitud.service;

import com.edutrack.shared.exception.BadRequestException;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.oferta.entity.OfertaPractica;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import com.edutrack.modules.solicitud.evento.PracticaFinalizada;
import org.springframework.context.ApplicationEventPublisher;
import com.edutrack.modules.solicitud.spi.ConsultaCurriculum;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.shared.exception.UnauthorizedException;
import com.edutrack.modules.convenio.api.ConvenioApi;
import com.edutrack.modules.empresa.api.EmpresaApi;
import com.edutrack.modules.evaluacion.entity.Evaluacion;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import com.edutrack.modules.solicitud.spi.ConsultaEvaluaciones;
import com.edutrack.modules.solicitud.spi.ConsultaHorasAprobadas;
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
import com.edutrack.modules.usuario.api.UsuarioApi;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

// Cada operación es atómica: si un paso falla (p. ej. al emitir la constancia o notificar),
// no quedan cambios a medias en la base de datos
@Transactional
@Service
@RequiredArgsConstructor
public class SolicitudService {

    private final SolicitudRepository solicitudRepository;
    private final UsuarioApi usuarioApi;
    private final EmpresaApi empresaApi;
    private final ConvenioApi convenioApi;
    private final NotificacionService notificacionService;
    private final ConsultaHorasAprobadas registroHorasApi;
    private final InstitucionService institucionService;
    private final ControlAcceso controlAcceso;
    private final ConsultaEvaluaciones evaluacionApi;
    private final ConsultaCurriculum curriculumApi;
    private final ApplicationEventPublisher eventos;

    private static final java.util.Set<EstadoSolicitud> ACTIVAS = java.util.EnumSet.of(
            EstadoSolicitud.APROBADA, EstadoSolicitud.EN_CURSO);
    private static final int MAX_PENDIENTES = 3;

    public List<SolicitudDTO> getAll() {
        // También lo invoca EduBot directamente: se valida aquí además de en el controller
        if (!controlAcceso.esCoordinacion()) {
            throw new UnauthorizedException("Solo la coordinación puede ver todas las solicitudes");
        }
        return solicitudRepository.findAll().stream().map(this::toDTO).collect(Collectors.toList());
    }

    /** Según el rol: estudiante = las suyas, empresa = las de su empresa, supervisor = las asignadas. */
    public List<SolicitudDTO> getMisSolicitudes(String email) {
        Usuario u = usuarioApi.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        return switch (u.getRol()) {
            case ESTUDIANTE  -> solicitudRepository.findByEstudianteId(u.getId())
                    .stream().map(this::toDTO).collect(Collectors.toList());
            case EMPRESA     -> getByEmpresa(email);
            case SUPERVISOR_EMPRESA -> solicitudRepository.findBySupervisorId(u.getId())
                    .stream().map(this::toDTO).collect(Collectors.toList());
            case COORDINADOR, ADMIN_INSTITUCION -> getAll();
            case PLATAFORMA -> List.of();   // la plataforma no ve prácticas
        };
    }

    public List<SolicitudDTO> getByEmpresa(String email) {
        Usuario u = usuarioApi.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        if (u.getEmpresa() == null) {
            throw new ResourceNotFoundException("Empresa no encontrada");
        }
        return solicitudRepository.findByEmpresaId(u.getEmpresa().getId())
                .stream().map(this::toDTO).collect(Collectors.toList());
    }

    public SolicitudDTO create(SolicitudRequestDTO dto, String email) {
        Usuario estudiante = usuarioApi.findByEmail(email)
                .orElseThrow(() -> new ResourceNotFoundException("Usuario no encontrado"));
        var convenio = convenioApi.findById(dto.getConvenioId())
                .orElseThrow(() -> new ResourceNotFoundException("Convenio no encontrado"));
        return toDTO(postular(estudiante, convenio, dto.getFechaInicio(), dto.getFechaFin(), dto.getDescripcion(), null));
    }

    /**
     * Crea la postulación (directa o desde una oferta). Reglas: hasta 3 postulaciones pendientes a la vez,
     * una sola por empresa, y ninguna si ya hay una práctica aprobada o en curso.
     */
    public Solicitud postular(Usuario estudiante, Convenio convenio, LocalDate fechaInicio, LocalDate fechaFin,
                              String descripcion, OfertaPractica oferta) {
        if (estudiante.getRol() != Rol.ESTUDIANTE) {
            throw new UnauthorizedException("Solo los estudiantes pueden crear solicitudes");
        }
        SolicitudRequestDTO dto = new SolicitudRequestDTO();
        dto.setConvenioId(convenio.getId());
        dto.setFechaInicio(fechaInicio);
        dto.setFechaFin(fechaFin);
        dto.setDescripcion(descripcion);
        if (!Boolean.TRUE.equals(convenio.getActivo()) || convenio.getEstado() == EstadoConvenio.VENCIDO) {
            throw new BadRequestException("El convenio con esta empresa no está vigente");
        }
        if (!dto.getFechaFin().isAfter(dto.getFechaInicio())) {
            throw new BadRequestException("La fecha de fin debe ser posterior a la de inicio");
        }
        if (dto.getFechaFin().isAfter(dto.getFechaInicio().plusYears(2))) {
            throw new BadRequestException("Una práctica no puede durar más de 2 años");
        }
        if (dto.getFechaFin().isAfter(convenio.getFechaFin())) {
            throw new BadRequestException("La práctica no puede terminar después del vencimiento del convenio ("
                    + convenio.getFechaFin() + ")");
        }
        if (dto.getDescripcion() != null && dto.getDescripcion().length() > 255) {
            throw new BadRequestException("La descripción no puede superar 255 caracteres");
        }
        // Una práctica a la vez; varias postulaciones pendientes (hasta 3) en empresas distintas
        if (solicitudRepository.existsByEstudianteIdAndEstadoIn(estudiante.getId(), ACTIVAS)) {
            throw new BadRequestException("Ya tienes una práctica aprobada o en curso");
        }
        if (solicitudRepository.existsByEstudianteIdAndEmpresaIdAndEstado(estudiante.getId(), convenio.getEmpresa().getId(),
                EstadoSolicitud.PENDIENTE)) {
            throw new BadRequestException("Ya tienes una postulación pendiente en esta empresa");
        }
        if (solicitudRepository.countByEstudianteIdAndEstado(estudiante.getId(), EstadoSolicitud.PENDIENTE) >= MAX_PENDIENTES) {
            throw new BadRequestException("Puedes tener hasta " + MAX_PENDIENTES + " postulaciones pendientes a la vez");
        }
        Solicitud solicitud = Solicitud.builder()
                .estudiante(estudiante)
                .empresa(convenio.getEmpresa())
                .convenio(convenio)
                .fechaInicio(dto.getFechaInicio())
                .fechaFin(dto.getFechaFin())
                .descripcion(dto.getDescripcion())
                .oferta(oferta)
                .estado(EstadoSolicitud.PENDIENTE)
                .evaluada(false)
                .build();
        Solicitud guardada = solicitudRepository.save(solicitud);
        notificarCoordinacion(guardada, "Nueva solicitud de práctica",
                estudiante.getNombre() + " postuló a " + convenio.getEmpresa().getNombre()
                        + (oferta != null ? " (oferta: " + oferta.getTitulo() + ")" : ""));
        return guardada;
    }

    /**
     * Transiciones permitidas por rol:
     *   COORDINADOR: PENDIENTE → APROBADA | RECHAZADA;  APROBADA | EN_CURSO → CANCELADA
     *   EMPRESA (la de la solicitud): APROBADA → EN_CURSO | RECHAZADA;  EN_CURSO → FINALIZADA
     *   SUPERVISOR_EMPRESA (asignado): APROBADA → EN_CURSO;  EN_CURSO → FINALIZADA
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

        // Empresa y supervisor pueden finalizar: si uno ya lo hizo, el otro recibe quién y cuándo
        if (actual == EstadoSolicitud.FINALIZADA && nuevoEstado == EstadoSolicitud.FINALIZADA) {
            String quien = solicitud.getFinalizadaPor() != null ? " por " + solicitud.getFinalizadaPor().getNombre() : "";
            String cuando = solicitud.getFinalizadaEn() != null
                    ? " el " + solicitud.getFinalizadaEn().format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy")) : "";
            throw new BadRequestException("Esta práctica ya fue finalizada" + quien + cuando + ".");
        }

        Usuario u = controlAcceso.actual();
        boolean permitida = switch (u.getRol()) {
            case COORDINADOR, ADMIN_INSTITUCION ->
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
            case SUPERVISOR_EMPRESA -> {
                controlAcceso.verificarParteEmpresaDe(solicitud);
                yield (actual == EstadoSolicitud.APROBADA && nuevoEstado == EstadoSolicitud.EN_CURSO)
                        || (actual == EstadoSolicitud.EN_CURSO && nuevoEstado == EstadoSolicitud.FINALIZADA);
            }
            case ESTUDIANTE -> throw new UnauthorizedException("Los estudiantes no pueden cambiar el estado");
            case PLATAFORMA -> throw new UnauthorizedException("La plataforma no gestiona prácticas");
        };
        if (!permitida) {
            throw new BadRequestException("No se puede pasar de " + actual + " a " + nuevoEstado);
        }
        String motivo = body.get("motivo") == null || body.get("motivo").isBlank() ? null : body.get("motivo").strip();
        if ((nuevoEstado == EstadoSolicitud.RECHAZADA || nuevoEstado == EstadoSolicitud.CANCELADA) && motivo == null) {
            throw new BadRequestException("Indica el motivo: se le comunicará al estudiante");
        }
        if (motivo != null && motivo.length() > 500) throw new BadRequestException("El motivo no puede superar 500 caracteres");

        // Solo se FINALIZA con las horas requeridas de la institución
        if (nuevoEstado == EstadoSolicitud.FINALIZADA) {
            int horasRequeridas  = institucionService.getHorasRequeridas(solicitud.getInstitucionId());
            int horasRegistradas = registroHorasApi.sumHorasAprobadas(solicitud.getId());
            if (horasRegistradas < horasRequeridas) {
                throw new BadRequestException(
                        "No se puede finalizar la práctica: el estudiante tiene "
                        + horasRegistradas + " de " + horasRequeridas + " horas aprobadas requeridas.");
            }
        }

        // Nota opcional del encargado al finalizar: va en el correo al estudiante (no se guarda)
        String nota = body.get("nota") == null || body.get("nota").isBlank() ? null : body.get("nota").strip();
        if (nota != null && nota.length() > 500) throw new BadRequestException("El mensaje no puede superar 500 caracteres");

        solicitud.setEstado(nuevoEstado);
        if (motivo != null) solicitud.setMotivoEstado(motivo);
        if (nuevoEstado == EstadoSolicitud.FINALIZADA) {
            solicitud.setFinalizadaEn(java.time.LocalDateTime.now());
            solicitud.setFinalizadaPor(u);
        }
        Solicitud saved = solicitudRepository.save(solicitud);
        if (nuevoEstado == EstadoSolicitud.FINALIZADA) {
            List<Usuario> otros = encargadosDe(saved).stream().filter(e -> !e.getId().equals(u.getId())).toList();
            List<Usuario> coordinacion = usuarioApi.findByInstitucionIdAndRolInAndActivoTrue(saved.getInstitucionId(),
                    List.of(Rol.COORDINADOR, Rol.ADMIN_INSTITUCION));
            String rolQuien = u.getRol() == Rol.SUPERVISOR_EMPRESA
                    ? "supervisor de " + saved.getEmpresa().getNombre() : saved.getEmpresa().getNombre();
            notificacionService.notificarPracticaFinalizada(saved, u, rolQuien, nota,
                    registroHorasApi.sumHorasAprobadas(saved.getId()), otros, coordinacion);
        } else {
            notificacionService.notificarCambioEstado(saved);
        }
        if (nuevoEstado == EstadoSolicitud.APROBADA) {
            // La empresa debe confirmar el inicio: se le avisa
            usuarioApi.findByEmpresaIdAndRol(saved.getEmpresa().getId(), Rol.EMPRESA).forEach(adminEmpresa ->
                    notificacionService.guardar(adminEmpresa.getId(), "Practicante aprobado",
                            "La coordinación aprobó la práctica de " + saved.getEstudiante().getNombre()
                                    + ". Confirma su inicio cuando empiece.", "INFO", "practicas?solicitud=" + saved.getId()));
        }
        // constancia la emite al escuchar el evento (síncrono, misma transacción)
        if (nuevoEstado == EstadoSolicitud.FINALIZADA) eventos.publishEvent(new PracticaFinalizada(saved));
        if (nuevoEstado == EstadoSolicitud.EN_CURSO) cerrarOtrasPostulaciones(saved);
        return toDTO(saved);
    }

    /**
     * La empresa asigna (o quita, con supervisorId null) el supervisor de una de sus prácticas.
     * El supervisor debe ser un SUPERVISOR_EMPRESA activo de la misma empresa.
     */
    public SolicitudDTO asignarSupervisor(Long id, Long supervisorId) {
        Solicitud solicitud = solicitudRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Solicitud no encontrada"));
        controlAcceso.verificarEmpresaDe(solicitud);

        Usuario supervisor = null;
        if (supervisorId != null) {
            supervisor = usuarioApi.findById(supervisorId)
                    .orElseThrow(() -> new ResourceNotFoundException("Supervisor no encontrado"));
            boolean valido = supervisor.getRol() == Rol.SUPERVISOR_EMPRESA
                    && Boolean.TRUE.equals(supervisor.getActivo())
                    && supervisor.getEmpresa() != null
                    && supervisor.getEmpresa().getId().equals(solicitud.getEmpresa().getId());
            if (!valido) {
                throw new BadRequestException("El supervisor debe ser un usuario activo de tu empresa");
            }
        }
        solicitud.setSupervisor(supervisor);
        return toDTO(solicitudRepository.save(solicitud));
    }

    /** Al empezar una práctica, las demás postulaciones pendientes del estudiante se cierran con motivo. */
    private void cerrarOtrasPostulaciones(Solicitud iniciada) {
        List<Solicitud> otras = solicitudRepository.findByEstudianteIdAndEstado(
                iniciada.getEstudiante().getId(), EstadoSolicitud.PENDIENTE);
        otras.forEach(o -> {
            o.setEstado(EstadoSolicitud.RECHAZADA);
            o.setMotivoEstado("El estudiante inició su práctica en " + iniciada.getEmpresa().getNombre());
        });
        solicitudRepository.saveAll(otras);
    }

    /** Quienes pueden finalizar: el supervisor asignado y los administradores de la empresa (activos). */
    private List<Usuario> encargadosDe(Solicitud s) {
        List<Usuario> lista = new java.util.ArrayList<>(usuarioApi.findByEmpresaIdAndRol(s.getEmpresa().getId(), Rol.EMPRESA).stream()
                .filter(e -> Boolean.TRUE.equals(e.getActivo())).toList());
        if (s.getSupervisor() != null && Boolean.TRUE.equals(s.getSupervisor().getActivo())) lista.add(s.getSupervisor());
        return lista;
    }

    private void notificarCoordinacion(Solicitud s, String titulo, String mensaje) {
        usuarioApi.findByInstitucionIdAndRolInAndActivoTrue(s.getInstitucionId(),
                        List.of(Rol.COORDINADOR, Rol.ADMIN_INSTITUCION))
                .forEach(u -> notificacionService.guardar(u.getId(), titulo, mensaje, "INFO", "practicas?solicitud=" + s.getId()));
    }

    private SolicitudDTO toDTO(Solicitud s) {
        // "evaluada" y el puntaje se refieren a la evaluación de quien consulta:
        // el estudiante ve la suya sobre la empresa; la empresa, la suya sobre el practicante
        Boolean evaluada = s.getEvaluada();
        Double puntajePromedio = null;
        TipoEvaluacion propia = switch (controlAcceso.rolActualONull()) {
            case ESTUDIANTE -> TipoEvaluacion.ESTUDIANTE_A_EMPRESA;
            case EMPRESA, SUPERVISOR_EMPRESA -> TipoEvaluacion.EMPRESA_A_ESTUDIANTE;
            case null, default -> null;
        };
        if (propia != null && s.getEstado() == EstadoSolicitud.FINALIZADA) {
            var evaluacion = evaluacionApi.findBySolicitudIdAndTipo(s.getId(), propia);
            evaluada = evaluacion.isPresent();
            puntajePromedio = evaluacion.map(Evaluacion::getPuntajePromedio).orElse(null);
        }
        // Solo para quien finaliza (empresa y supervisor): avisa en sus pantallas que ya puede cerrar la práctica
        Boolean horasCompletas = null;
        if (s.getEstado() == EstadoSolicitud.EN_CURSO && propia == TipoEvaluacion.EMPRESA_A_ESTUDIANTE) {
            Integer aprobadas = registroHorasApi.sumHorasAprobadas(s.getId());
            horasCompletas = aprobadas != null && aprobadas >= institucionService.getHorasRequeridas(s.getInstitucionId());
        }

        return SolicitudDTO.builder()
                .horasCompletas(horasCompletas)
                .finalizadaPor(s.getFinalizadaPor() != null ? s.getFinalizadaPor().getNombre() : null)
                .finalizadaEn(s.getFinalizadaEn())
                .id(s.getId())
                .estado(s.getEstado())
                .fechaInicio(s.getFechaInicio())
                .fechaFin(s.getFechaFin())
                .descripcion(s.getDescripcion())
                .motivoEstado(s.getMotivoEstado())
                .ofertaId(s.getOferta() != null ? s.getOferta().getId() : null)
                .ofertaTitulo(s.getOferta() != null ? s.getOferta().getTitulo() : null)
                .evaluada(evaluada)
                .puntajePromedio(puntajePromedio)
                .estudiante(s.getEstudiante() == null ? null : SolicitudDTO.EstudianteInfo.builder()
                        .id(s.getEstudiante().getId())
                        .nombre(s.getEstudiante().getNombre())
                        .email(s.getEstudiante().getEmail())
                        .carrera(s.getEstudiante().getCarrera())
                        .tieneCv(curriculumApi.existsByUsuarioId(s.getEstudiante().getId()))
                        .build())
                .supervisor(s.getSupervisor() == null ? null : SolicitudDTO.SupervisorInfo.builder()
                        .id(s.getSupervisor().getId())
                        .nombre(s.getSupervisor().getNombre())
                        .build())
                .empresa(s.getEmpresa() == null ? null : SolicitudDTO.EmpresaInfo.builder()
                        .id(s.getEmpresa().getId())
                        .nombre(s.getEmpresa().getNombre())
                        .build())
                .build();
    }
}