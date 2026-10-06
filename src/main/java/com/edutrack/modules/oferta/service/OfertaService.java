package com.edutrack.modules.oferta.service;
// Ofertas de prácticas: las publica la empresa (con convenio vigente), postulan los estudiantes de la institución
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.exception.ResourceNotFoundException;
import com.edutrack.common.exception.UnauthorizedException;
import com.edutrack.modules.convenio.entity.Convenio;
import com.edutrack.modules.convenio.entity.EstadoConvenio;
import com.edutrack.modules.convenio.repository.ConvenioRepository;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.oferta.dto.OfertaDTO;
import com.edutrack.modules.oferta.dto.OfertaRequest;
import com.edutrack.modules.oferta.entity.OfertaPractica;
import com.edutrack.modules.oferta.repository.OfertaPracticaRepository;
import com.edutrack.modules.solicitud.dto.SolicitudDTO;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.solicitud.service.SolicitudService;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.security.ControlAcceso;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class OfertaService {

    private static final int MAX_AVISADOS = 500;

    private final OfertaPracticaRepository ofertaRepository;
    private final ConvenioRepository       convenioRepository;
    private final SolicitudRepository      solicitudRepository;
    private final SolicitudService         solicitudService;
    private final UsuarioRepository        usuarioRepository;
    private final NotificacionService      notificacionService;
    private final ControlAcceso            controlAcceso;

    /**
     * Estudiante: las abiertas dirigidas a su carrera. Empresa (y sus supervisores): las suyas.
     * Coordinación: todas, para moderarlas.
     */
    public List<OfertaDTO> listar() {
        Usuario yo = controlAcceso.actual();
        return switch (yo.getRol()) {
            case ESTUDIANTE -> ofertaRepository.findByEstadoAndCierrePostulacionGreaterThanEqualOrderByCreadoEnDesc(
                            OfertaPractica.Estado.ABIERTA, LocalDate.now()).stream()
                    .filter(o -> paraCarrera(o, yo.getCarrera()))
                    .map(o -> {
                        OfertaDTO dto = OfertaDTO.de(o);
                        dto.setYaPostule(solicitudRepository.existsByEstudianteIdAndOfertaId(yo.getId(), o.getId()));
                        return dto;
                    }).toList();
            case EMPRESA, SUPERVISOR_EMPRESA -> yo.getEmpresa() == null ? List.of()
                    : conPostulantes(ofertaRepository.findByEmpresaIdOrderByCreadoEnDesc(yo.getEmpresa().getId()));
            case COORDINADOR, ADMIN_INSTITUCION -> conPostulantes(ofertaRepository.findAllByOrderByCreadoEnDesc());
            case PLATAFORMA -> List.of();
        };
    }

    @Transactional
    public OfertaDTO crear(OfertaRequest req) {
        Usuario yo = empresaAdmin();
        validarFechas(req);
        OfertaPractica oferta = OfertaPractica.builder()
                .empresa(yo.getEmpresa())
                .convenio(convenioPara(yo, req.getFechaFin()))
                .creadoPor(yo)
                .estado(OfertaPractica.Estado.ABIERTA)
                .build();
        aplicar(oferta, req);
        OfertaPractica guardada = ofertaRepository.save(oferta);
        avisarEstudiantes(guardada);
        log.info("Oferta {} publicada por la empresa {}", guardada.getId(), yo.getEmpresa().getId());
        return OfertaDTO.de(guardada);
    }

    @Transactional
    public OfertaDTO editar(Long id, OfertaRequest req) {
        Usuario yo = empresaAdmin();
        OfertaPractica oferta = propia(id, yo);
        validarFechas(req);
        oferta.setConvenio(convenioPara(yo, req.getFechaFin()));
        aplicar(oferta, req);
        return conPostulantes(List.of(ofertaRepository.save(oferta))).get(0);
    }

    /** La empresa la cierra (cubrió las vacantes) o la coordinación la retira (moderación). */
    @Transactional
    public OfertaDTO cerrar(Long id) {
        Usuario yo = controlAcceso.actual();
        OfertaPractica oferta = ofertaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Oferta no encontrada"));
        boolean esCoordinacion = yo.getRol() != null && yo.getRol().esCoordinacion();
        if (!esCoordinacion) propia(id, empresaAdmin());
        oferta.setEstado(OfertaPractica.Estado.CERRADA);
        return conPostulantes(List.of(ofertaRepository.save(oferta))).get(0);
    }

    /** El estudiante postula: se crea su solicitud con las fechas de la oferta (la empresa ve su CV). */
    @Transactional
    public SolicitudDTO postular(Long id, String mensaje) {
        Usuario yo = controlAcceso.actual();
        if (yo.getRol() != Rol.ESTUDIANTE) throw new UnauthorizedException("Solo los estudiantes postulan");
        OfertaPractica oferta = ofertaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Oferta no encontrada"));
        if (!oferta.admitePostulaciones()) throw new BadRequestException("La oferta ya no recibe postulaciones");
        if (!paraCarrera(oferta, yo.getCarrera())) throw new BadRequestException("La oferta no está dirigida a tu carrera");
        if (solicitudRepository.existsByEstudianteIdAndOfertaId(yo.getId(), id)) throw new BadRequestException("Ya postulaste a esta oferta");
        String descripcion = mensaje == null || mensaje.isBlank() ? "Postulación a: " + oferta.getTitulo() : mensaje.strip();
        if (descripcion.length() > 255) throw new BadRequestException("El mensaje no puede superar 255 caracteres");
        Solicitud s = solicitudService.postular(yo, oferta.getConvenio(), oferta.getFechaInicio(), oferta.getFechaFin(), descripcion, oferta);

        for (Usuario admin : usuarioRepository.findByEmpresaIdAndRol(oferta.getEmpresa().getId(), Rol.EMPRESA)) {
            notificacionService.guardar(admin.getId(), "Nuevo postulante",
                    yo.getNombre() + " postuló a tu oferta «" + oferta.getTitulo() + "»", "INFO", "ofertas?oferta=" + id);
        }
        return solicitudService.getMisSolicitudes(yo.getEmail()).stream()
                .filter(d -> d.getId().equals(s.getId())).findFirst().orElseThrow();
    }

    /** Postulantes de una oferta (empresa dueña o coordinación). */
    public List<SolicitudDTO> postulantes(Long id) {
        Usuario yo = controlAcceso.actual();
        OfertaPractica oferta = ofertaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Oferta no encontrada"));
        boolean permitido = (yo.getRol() != null && yo.getRol().esCoordinacion())
                || (yo.getEmpresa() != null && yo.getEmpresa().getId().equals(oferta.getEmpresa().getId())
                    && (yo.getRol() == Rol.EMPRESA || yo.getRol() == Rol.SUPERVISOR_EMPRESA));
        if (!permitido) throw new UnauthorizedException("No tienes acceso a esta oferta");
        Set<Long> ids = solicitudRepository.findByOfertaIdOrderByCreadoEnDesc(id).stream().map(Solicitud::getId)
                .collect(Collectors.toSet());
        return solicitudService.getMisSolicitudes(yo.getEmail()).stream().filter(d -> ids.contains(d.getId())).toList();
    }

    // ─── Reglas ──────────────────────────────────────────────────────────────

    private void aplicar(OfertaPractica o, OfertaRequest req) {
        o.setTitulo(req.getTitulo().strip());
        o.setDescripcion(req.getDescripcion().strip());
        o.setRequisitos(limpiar(req.getRequisitos()));
        o.setArea(limpiar(req.getArea()));
        o.setModalidad(req.getModalidad());
        o.setVacantes(req.getVacantes());
        List<String> carreras = Optional.ofNullable(req.getCarreras()).orElse(List.of()).stream()
                .map(String::strip).filter(c -> !c.isEmpty()).distinct().toList();
        if (carreras.stream().anyMatch(c -> c.contains("|"))) throw new BadRequestException("Nombre de carrera no válido");
        o.setCarreras(carreras.isEmpty() ? null : String.join("|", carreras));
        o.setFechaInicio(req.getFechaInicio());
        o.setFechaFin(req.getFechaFin());
        o.setCierrePostulacion(req.getCierrePostulacion());
    }

    private void validarFechas(OfertaRequest req) {
        LocalDate hoy = LocalDate.now();
        if (req.getCierrePostulacion().isBefore(hoy)) throw new BadRequestException("El cierre de postulación no puede estar en el pasado");
        if (!req.getFechaFin().isAfter(req.getFechaInicio())) throw new BadRequestException("La práctica debe terminar después de empezar");
        if (req.getCierrePostulacion().isAfter(req.getFechaInicio())) {
            throw new BadRequestException("Las postulaciones deben cerrar antes de que empiece la práctica");
        }
        if (req.getFechaFin().isAfter(req.getFechaInicio().plusYears(2))) throw new BadRequestException("Una práctica no puede durar más de 2 años");
    }

    /** Convenio vigente de la empresa que cubre toda la práctica. */
    private Convenio convenioPara(Usuario yo, LocalDate fechaFin) {
        return convenioRepository.findByEmpresaId(yo.getEmpresa().getId()).stream()
                .filter(c -> Boolean.TRUE.equals(c.getActivo()) && c.getEstado() != EstadoConvenio.VENCIDO)
                .filter(c -> !c.getFechaFin().isBefore(fechaFin))
                .max(Comparator.comparing(Convenio::getFechaFin))
                .orElseThrow(() -> new BadRequestException(
                        "Tu empresa necesita un convenio vigente con la institución que cubra hasta el " + fechaFin));
    }

    private Usuario empresaAdmin() {
        Usuario yo = controlAcceso.actual();
        if (yo.getRol() != Rol.EMPRESA || yo.getEmpresa() == null) {
            throw new UnauthorizedException("Solo el administrador de la empresa publica ofertas");
        }
        return yo;
    }

    private OfertaPractica propia(Long id, Usuario yo) {
        OfertaPractica o = ofertaRepository.findById(id).orElseThrow(() -> new ResourceNotFoundException("Oferta no encontrada"));
        if (!o.getEmpresa().getId().equals(yo.getEmpresa().getId())) throw new UnauthorizedException("No es una oferta de tu empresa");
        return o;
    }

    private static boolean paraCarrera(OfertaPractica o, String carrera) {
        if (o.getCarreras() == null) return true;
        return carrera != null && Arrays.stream(o.getCarreras().split("\\|")).anyMatch(c -> c.equalsIgnoreCase(carrera));
    }

    private List<OfertaDTO> conPostulantes(List<OfertaPractica> ofertas) {
        return ofertas.stream().map(o -> {
            OfertaDTO dto = OfertaDTO.de(o);
            dto.setPostulantes(solicitudRepository.countByOfertaId(o.getId()));
            return dto;
        }).toList();
    }

    /** Aviso a los estudiantes de las carreras destino que no tienen una práctica en curso. */
    private void avisarEstudiantes(OfertaPractica o) {
        Set<EstadoSolicitud> activas = EnumSet.of(EstadoSolicitud.APROBADA, EstadoSolicitud.EN_CURSO);
        List<Usuario> destinatarios = usuarioRepository.findByRolAndActivoTrueOrderByNombre(Rol.ESTUDIANTE).stream()
                .filter(e -> Boolean.TRUE.equals(e.getEmailVerificado()) && paraCarrera(o, e.getCarrera()))
                .filter(e -> !solicitudRepository.existsByEstudianteIdAndEstadoIn(e.getId(), activas))
                .limit(MAX_AVISADOS).toList();
        if (destinatarios.isEmpty()) return;
        notificacionService.guardarVarios(destinatarios, "Nueva oferta de prácticas",
                o.getEmpresa().getNombre() + " busca practicantes: " + o.getTitulo(), "INFO", "ofertas?oferta=" + o.getId());
    }

    private static String limpiar(String texto) {
        return texto == null || texto.isBlank() ? null : texto.strip();
    }
}
