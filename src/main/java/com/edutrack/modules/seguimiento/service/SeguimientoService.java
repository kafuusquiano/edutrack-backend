package com.edutrack.modules.seguimiento.service;
// Plan de prácticas (aprobado por la coordinación) y bitácora semanal (revisada por el supervisor)
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.modules.horas.service.RegistroHorasService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.seguimiento.dto.*;
import com.edutrack.modules.seguimiento.entity.InformeSemanal;
import com.edutrack.modules.seguimiento.entity.PlanPractica;
import com.edutrack.modules.seguimiento.repository.InformeSemanalRepository;
import com.edutrack.modules.seguimiento.repository.PlanPracticaRepository;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;

@Service
@RequiredArgsConstructor
public class SeguimientoService {

    private static final Set<EstadoSolicitud> ACTIVAS = EnumSet.of(EstadoSolicitud.APROBADA, EstadoSolicitud.EN_CURSO);

    private final PlanPracticaRepository   planRepository;
    private final InformeSemanalRepository informeRepository;
    private final SolicitudRepository      solicitudRepository;
    private final UsuarioRepository        usuarioRepository;
    private final RegistroHorasService     horasService;
    private final NotificacionService      notificacionService;
    private final ControlAcceso            controlAcceso;

    // ─── Plan de prácticas ───────────────────────────────────────────────────

    /** El plan de la práctica, o null si aún no se redactó. */
    public PlanPracticaDTO getPlan(Long solicitudId) {
        Solicitud s = solicitud(solicitudId);
        controlAcceso.verificarLectura(s);
        return planRepository.findBySolicitudId(solicitudId).map(p -> aDto(p, controlAcceso.actual())).orElse(null);
    }

    /** Lo redactan o corrigen el estudiante, la empresa o el supervisor, mientras no esté enviado ni aprobado. */
    @Transactional
    public PlanPracticaDTO guardarPlan(Long solicitudId, PlanPracticaRequest req) {
        Usuario yo = controlAcceso.actual();
        Solicitud s = solicitud(solicitudId);
        verificarParte(yo, s);
        verificarActiva(s);
        PlanPractica plan = planRepository.findBySolicitudId(solicitudId)
                .orElseGet(() -> PlanPractica.builder().solicitud(s).build());
        if (plan.getEstado() == PlanPractica.Estado.ENVIADO || plan.getEstado() == PlanPractica.Estado.APROBADO) {
            throw new BadRequestException(plan.getEstado() == PlanPractica.Estado.APROBADO
                    ? "El plan ya está aprobado: pide a la coordinación que lo reabra para cambiarlo"
                    : "El plan está en revisión: espera la respuesta de la coordinación");
        }
        plan.setObjetivos(req.getObjetivos().strip());
        plan.setActividades(req.getActividades().strip());
        plan.setHorario(req.getHorario() == null || req.getHorario().isBlank() ? null : req.getHorario().strip());
        plan.setActualizadoPor(yo);
        return aDto(planRepository.save(plan), yo);
    }

    @Transactional
    public PlanPracticaDTO enviarPlan(Long solicitudId) {
        Usuario yo = controlAcceso.actual();
        Solicitud s = solicitud(solicitudId);
        verificarParte(yo, s);
        verificarActiva(s);
        PlanPractica plan = planRepository.findBySolicitudId(solicitudId)
                .orElseThrow(() -> new BadRequestException("Primero redacta el plan"));
        if (plan.getEstado() != PlanPractica.Estado.BORRADOR && plan.getEstado() != PlanPractica.Estado.OBSERVADO) {
            throw new BadRequestException("El plan ya fue enviado");
        }
        plan.setEstado(PlanPractica.Estado.ENVIADO);
        plan.setActualizadoPor(yo);
        for (Usuario coord : coordinacion(s)) {
            notificacionService.guardarSiNoPendiente(coord.getId(), "Plan de prácticas por revisar",
                    s.getEstudiante().getNombre() + " envió su plan de prácticas en " + s.getEmpresa().getNombre(),
                    "INFO", "practicas?solicitud=" + s.getId());
        }
        return aDto(planRepository.save(plan), yo);
    }

    /**
     * La coordinación aprueba u observa el plan. También puede reabrir uno aprobado
     * (queda OBSERVADO con el motivo) para que lo corrijan.
     */
    @Transactional
    public PlanPracticaDTO revisarPlan(Long solicitudId, RevisionRequest req) {
        Usuario yo = controlAcceso.actual();
        if (yo.getRol() == null || !yo.getRol().esCoordinacion()) {
            throw new UnauthorizedException("Solo la coordinación aprueba los planes de prácticas");
        }
        Solicitud s = solicitud(solicitudId);
        PlanPractica plan = planRepository.findBySolicitudId(solicitudId)
                .orElseThrow(() -> new ResourceNotFoundException("La práctica no tiene plan"));
        String comentario = limpiar(req.getComentario());
        if (req.isAprobar()) {
            if (plan.getEstado() != PlanPractica.Estado.ENVIADO) throw new BadRequestException("Solo se aprueba un plan enviado");
            plan.setEstado(PlanPractica.Estado.APROBADO);
            plan.setObservacion(comentario);
        } else {
            if (comentario == null) throw new BadRequestException("Indica qué hay que corregir");
            if (plan.getEstado() == PlanPractica.Estado.BORRADOR) throw new BadRequestException("El plan todavía no se envió");
            plan.setEstado(PlanPractica.Estado.OBSERVADO);
            plan.setObservacion(comentario);
        }
        plan.setRevisadoPor(yo);
        plan.setRevisadoEn(LocalDateTime.now());

        String titulo = req.isAprobar() ? "Plan de prácticas aprobado" : "Plan de prácticas con observaciones";
        String mensaje = req.isAprobar() ? "La coordinación aprobó el plan de prácticas"
                : "La coordinación pidió cambios: " + comentario;
        String tipo = req.isAprobar() ? "EXITO" : "ALERTA";
        notificacionService.guardar(s.getEstudiante().getId(), titulo, mensaje, tipo, "practicas?solicitud=" + s.getId());
        for (Usuario revisor : horasService.revisoresDe(s)) {
            notificacionService.guardar(revisor.getId(), titulo,
                    mensaje + " (" + s.getEstudiante().getNombre() + ")", tipo, "practicas?solicitud=" + s.getId());
        }
        return aDto(planRepository.save(plan), yo);
    }

    /** Coordinación: planes enviados que esperan su revisión. */
    public List<PlanPracticaDTO> planesPorRevisar() {
        Usuario yo = controlAcceso.actual();
        if (yo.getRol() == null || !yo.getRol().esCoordinacion()) throw new UnauthorizedException("Solo para la coordinación");
        return planRepository.findByEstadoOrderByActualizadoEnAsc(PlanPractica.Estado.ENVIADO).stream()
                .map(p -> aDto(p, yo)).toList();
    }

    // ─── Bitácora semanal ────────────────────────────────────────────────────

    public List<InformeSemanalDTO> getInformes(Long solicitudId) {
        controlAcceso.verificarLectura(solicitud(solicitudId));
        return informeRepository.findBySolicitudIdOrderBySemanaInicioDesc(solicitudId).stream().map(InformeSemanalDTO::de).toList();
    }

    /** El estudiante escribe (o corrige, mientras no esté revisado) el informe de una semana. */
    @Transactional
    public InformeSemanalDTO guardarInforme(Long solicitudId, InformeSemanalRequest req) {
        Solicitud s = solicitud(solicitudId);
        controlAcceso.verificarEstudianteDe(s);
        verificarActiva(s);
        LocalDate lunes = req.getSemana().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
        if (lunes.isAfter(LocalDate.now())) throw new BadRequestException("No puedes informar una semana que aún no empieza");
        if (lunes.plusDays(6).isBefore(s.getFechaInicio())) {
            throw new BadRequestException("Esa semana es anterior al inicio de la práctica");
        }
        if (lunes.isAfter(s.getFechaFin())) throw new BadRequestException("Esa semana es posterior al fin de la práctica");

        InformeSemanal informe = informeRepository.findBySolicitudIdAndSemanaInicio(solicitudId, lunes)
                .orElseGet(() -> InformeSemanal.builder().solicitud(s).semanaInicio(lunes).build());
        if (informe.getEstado() == InformeSemanal.Estado.REVISADO) {
            throw new BadRequestException("El informe de esa semana ya fue revisado");
        }
        boolean nuevo = informe.getId() == null;
        informe.setActividades(req.getActividades().strip());
        informe.setAprendizajes(limpiar(req.getAprendizajes()));
        informe.setDificultades(limpiar(req.getDificultades()));
        InformeSemanal guardado = informeRepository.save(informe);
        if (nuevo) {
            for (Usuario revisor : horasService.revisoresDe(s)) {
                notificacionService.guardarSiNoPendiente(revisor.getId(), "Informe semanal por revisar",
                        s.getEstudiante().getNombre() + " envió su informe semanal", "INFO", "practicas?solicitud=" + s.getId());
            }
        }
        return InformeSemanalDTO.de(guardado);
    }

    @Transactional
    public void eliminarInforme(Long informeId) {
        InformeSemanal informe = informe(informeId);
        controlAcceso.verificarEstudianteDe(informe.getSolicitud());
        if (informe.getEstado() == InformeSemanal.Estado.REVISADO) throw new BadRequestException("Un informe revisado no se puede eliminar");
        informeRepository.delete(informe);
    }

    /** La empresa, el supervisor asignado o la coordinación lo revisan, con un comentario opcional. */
    @Transactional
    public InformeSemanalDTO revisarInforme(Long informeId, RevisionRequest req) {
        Usuario yo = controlAcceso.actual();
        InformeSemanal informe = informe(informeId);
        Solicitud s = informe.getSolicitud();
        if (!esRevisor(yo, s)) throw new UnauthorizedException("No puedes revisar los informes de esta práctica");
        informe.setEstado(InformeSemanal.Estado.REVISADO);
        informe.setComentario(limpiar(req.getComentario()));
        informe.setRevisadoPor(yo);
        informe.setRevisadoEn(LocalDateTime.now());
        notificacionService.guardar(s.getEstudiante().getId(), "Informe semanal revisado",
                yo.getNombre() + " revisó tu informe de la semana del " + informe.getSemanaInicio()
                        + (informe.getComentario() != null ? ": " + informe.getComentario() : ""),
                "INFO", "practicas?solicitud=" + s.getId());
        return InformeSemanalDTO.de(informeRepository.save(informe));
    }

    /** Bandeja de la empresa o el supervisor: informes enviados sin revisar. */
    public List<InformeSemanalDTO> informesPorRevisar() {
        Usuario yo = controlAcceso.actual();
        List<Solicitud> practicas = switch (yo.getRol()) {
            case EMPRESA -> yo.getEmpresa() == null ? List.of() : solicitudRepository.findByEmpresaId(yo.getEmpresa().getId());
            case SUPERVISOR_EMPRESA -> solicitudRepository.findBySupervisorId(yo.getId());
            case COORDINADOR, ADMIN_INSTITUCION -> solicitudRepository.findAll();
            case ESTUDIANTE, PLATAFORMA -> throw new UnauthorizedException("Solo para quien revisa");
        };
        if (practicas.isEmpty()) return List.of();
        return informeRepository.findBySolicitudIdInAndEstadoOrderBySemanaInicioAsc(
                practicas.stream().map(Solicitud::getId).toList(), InformeSemanal.Estado.ENVIADO).stream()
                .map(InformeSemanalDTO::de).toList();
    }

    // ─── Reglas ──────────────────────────────────────────────────────────────

    private PlanPracticaDTO aDto(PlanPractica p, Usuario yo) {
        boolean abierto = p.getEstado() == PlanPractica.Estado.BORRADOR || p.getEstado() == PlanPractica.Estado.OBSERVADO;
        boolean puedeEditar = abierto && esParte(yo, p.getSolicitud()) && ACTIVAS.contains(p.getSolicitud().getEstado());
        boolean puedeRevisar = yo.getRol() != null && yo.getRol().esCoordinacion() && p.getEstado() != PlanPractica.Estado.BORRADOR;
        return PlanPracticaDTO.de(p, puedeEditar, puedeRevisar);
    }

    /** Estudiante de la práctica, administrador de su empresa o supervisor asignado. */
    private boolean esParte(Usuario u, Solicitud s) {
        if (u.getRol() == null) return false;
        return switch (u.getRol()) {
            case ESTUDIANTE -> s.getEstudiante().getId().equals(u.getId());
            case EMPRESA -> u.getEmpresa() != null && u.getEmpresa().getId().equals(s.getEmpresa().getId());
            case SUPERVISOR_EMPRESA -> s.getSupervisor() != null && s.getSupervisor().getId().equals(u.getId());
            default -> false;
        };
    }

    private boolean esRevisor(Usuario u, Solicitud s) {
        return u.getRol() != null && (u.getRol().esCoordinacion() || (u.getRol() != Rol.ESTUDIANTE && esParte(u, s)));
    }

    private void verificarParte(Usuario u, Solicitud s) {
        if (!esParte(u, s)) throw new UnauthorizedException("Solo el estudiante y la empresa de esta práctica pueden hacerlo");
    }

    private void verificarActiva(Solicitud s) {
        if (!ACTIVAS.contains(s.getEstado())) throw new BadRequestException("La práctica no está activa");
    }

    private List<Usuario> coordinacion(Solicitud s) {
        return usuarioRepository.findByInstitucionIdAndRolInAndActivoTrue(s.getInstitucionId(),
                List.of(Rol.COORDINADOR, Rol.ADMIN_INSTITUCION));
    }

    private Solicitud solicitud(Long id) {
        return solicitudRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Práctica no encontrada"));
    }

    private InformeSemanal informe(Long id) {
        return informeRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Informe no encontrado"));
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
