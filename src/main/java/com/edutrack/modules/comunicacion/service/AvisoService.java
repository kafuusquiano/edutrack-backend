package com.edutrack.modules.comunicacion.service;
// Bandeja de avisos con adjuntos (también video) y confirmación de lectura. Coordinación escribe a estudiantes,
// empresas y supervisores; la empresa, a sus practicantes y sus supervisores; el supervisor, a sus practicantes.
import com.edutrack.shared.exception.BadRequestException;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.shared.exception.UnauthorizedException;
import com.edutrack.shared.service.EmailService;
import com.edutrack.modules.comunicacion.dto.AdjuntoDTO;
import com.edutrack.modules.comunicacion.dto.AvisoDTO;
import com.edutrack.modules.comunicacion.dto.AvisoRequest;
import com.edutrack.modules.comunicacion.dto.DestinatarioDTO;
import com.edutrack.modules.comunicacion.dto.OpcionesAvisoDTO;
import com.edutrack.modules.comunicacion.entity.Adjunto;
import com.edutrack.modules.comunicacion.entity.AlcanceAviso;
import com.edutrack.modules.comunicacion.entity.Aviso;
import com.edutrack.modules.comunicacion.entity.AvisoDestinatario;
import com.edutrack.shared.realtime.EventosTiempoReal;
import com.edutrack.modules.comunicacion.repository.AdjuntoRepository;
import com.edutrack.modules.comunicacion.repository.AvisoDestinatarioRepository;
import com.edutrack.modules.comunicacion.repository.AvisoRepository;
import com.edutrack.modules.notificacion.api.NotificacionApi;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.api.SolicitudApi;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.api.UsuarioApi;
import com.edutrack.security.ControlAcceso;
import com.edutrack.security.LimitadorIntentos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AvisoService {

    private static final int AVISOS_POR_HORA = 20;
    private static final Set<EstadoSolicitud> PRACTICA_ACTIVA = EnumSet.of(EstadoSolicitud.APROBADA, EstadoSolicitud.EN_CURSO);

    private final AvisoRepository             avisoRepository;
    private final AvisoDestinatarioRepository destinatarioRepository;
    private final AdjuntoRepository           adjuntoRepository;
    private final AdjuntoService              adjuntoService;
    private final UsuarioApi           usuarioApi;
    private final SolicitudApi         solicitudApi;
    private final NotificacionService         notificacionService;
    private final NotificacionApi      notificacionApi;
    private final EmailService                emailService;
    private final EventosTiempoReal           eventos;
    private final LimitadorIntentos           limitador;
    private final ControlAcceso               controlAcceso;

    // ─── Quien envía ─────────────────────────────────────────────────────────

    /** Alcances y personas que puede elegir el usuario actual al redactar. */
    public OpcionesAvisoDTO opciones() {
        Usuario yo = controlAcceso.actual();
        List<Usuario> personas = personasPosibles(yo);
        List<String> carreras = yo.getRol().esCoordinacion()
                ? personas.stream().filter(u -> u.getRol() == Rol.ESTUDIANTE).map(Usuario::getCarrera)
                        .filter(c -> c != null && !c.isBlank()).distinct().sorted().toList()
                : List.of();
        return new OpcionesAvisoDTO(alcancesDe(yo), personas.stream().map(OpcionesAvisoDTO.Persona::de).toList(), carreras);
    }

    @Transactional
    public AvisoDTO crear(AvisoRequest req, List<MultipartFile> archivos) {
        Usuario yo = controlAcceso.actual();
        archivos = AdjuntoService.normalizar(archivos);
        if (!alcancesDe(yo).contains(req.getAlcance())) {
            throw new BadRequestException("No puedes enviar avisos con ese alcance");
        }
        limitador.verificar("avisos:" + yo.getId(), AVISOS_POR_HORA, Duration.ofHours(1),
                "Enviaste muchos avisos en la última hora. Inténtalo más tarde.");

        List<Usuario> posibles = personasPosibles(yo);
        List<Usuario> estudiantes = conRol(posibles, Rol.ESTUDIANTE);
        List<Usuario> destinatarios;
        String detalle;
        switch (req.getAlcance()) {
            case SELECCION -> {
                Set<Long> ids = new LinkedHashSet<>(Optional.ofNullable(req.getEstudianteIds()).orElse(List.of()));
                if (ids.isEmpty()) throw new BadRequestException("Elige al menos un destinatario");
                Map<Long, Usuario> porId = posibles.stream().collect(Collectors.toMap(Usuario::getId, u -> u));
                if (!porId.keySet().containsAll(ids)) {
                    throw new BadRequestException("Solo puedes enviar avisos a las personas de tu lista");
                }
                destinatarios = ids.stream().map(porId::get).toList();
                boolean soloEstudiantes = destinatarios.stream().allMatch(u -> u.getRol() == Rol.ESTUDIANTE);
                detalle = destinatarios.size() == 1 ? destinatarios.get(0).getNombre()
                        : destinatarios.size() + (soloEstudiantes ? " estudiantes" : " personas");
            }
            case CARRERA -> {
                String carrera = Optional.ofNullable(req.getCarrera()).map(String::trim).orElse("");
                if (carrera.isEmpty()) throw new BadRequestException("Elige la carrera");
                destinatarios = estudiantes.stream().filter(u -> carrera.equalsIgnoreCase(u.getCarrera())).toList();
                detalle = carrera;
            }
            case INSTITUCION -> {
                destinatarios = estudiantes;
                detalle = "Todos los estudiantes";
            }
            case PRACTICANTES -> {
                destinatarios = estudiantes;
                detalle = "Todos mis practicantes";
            }
            case EMPRESAS -> {
                destinatarios = conRol(posibles, Rol.EMPRESA);
                detalle = "Todas las empresas";
            }
            case SUPERVISORES -> {
                destinatarios = conRol(posibles, Rol.SUPERVISOR_EMPRESA);
                detalle = yo.getRol().esCoordinacion() ? "Todos los supervisores" : "Mis supervisores";
            }
            default -> throw new BadRequestException("Alcance no válido");
        }
        if (destinatarios.isEmpty()) throw new BadRequestException("No hay destinatarios que cumplan ese criterio");

        LocalDate limite = req.isRequiereAccion() ? req.getFechaLimite() : null;
        if (limite != null && limite.isBefore(LocalDate.now())) {
            throw new BadRequestException("La fecha límite no puede estar en el pasado");
        }

        Aviso aviso = avisoRepository.save(Aviso.builder()
                .autor(yo)
                .titulo(unaLinea(req.getTitulo()))
                .cuerpo(req.getCuerpo().trim())
                .alcance(req.getAlcance())
                .alcanceDetalle(detalle.length() > 150 ? detalle.substring(0, 150) : detalle)
                .importante(req.isImportante())
                .requiereAccion(req.isRequiereAccion())
                .fechaLimite(limite)
                .build());
        destinatarioRepository.saveAll(destinatarios.stream()
                .map(u -> AvisoDestinatario.builder().aviso(aviso).usuario(u).build()).toList());
        List<AdjuntoDTO> adjuntos = adjuntoService.guardarDeAviso(archivos, aviso, yo).stream().map(AdjuntoDTO::de).toList();

        notificacionService.guardarVarios(destinatarios,
                (aviso.getImportante() ? "Aviso importante: " : "Nuevo aviso: ") + aviso.getTitulo(),
                yo.getNombre() + ": " + extracto(aviso.getCuerpo(), 180),
                aviso.getImportante() ? "ALERTA" : "INFO",
                enlace(aviso.getId()));
        eventos.publicar(destinatarios.stream().map(Usuario::getId).toList(), EventosTiempoReal.AVISO,
                Map.of("id", aviso.getId()));
        if (aviso.getImportante()) enviarCorreos(aviso, destinatarios);

        log.info("Aviso {} enviado a {} destinatarios", aviso.getId(), destinatarios.size());
        return AvisoDTO.enviado(aviso, adjuntos, destinatarios.size(), 0, 0);
    }

    public List<AvisoDTO> enviados() {
        List<Aviso> avisos = avisoRepository.findByAutorIdOrderByCreadoEnDesc(controlAcceso.actual().getId());
        if (avisos.isEmpty()) return List.of();
        List<Long> ids = avisos.stream().map(Aviso::getId).toList();
        Map<Long, long[]> stats = new HashMap<>();
        for (Object[] f : destinatarioRepository.estadisticas(ids)) {
            stats.put((Long) f[0], new long[]{(Long) f[1], (Long) f[2], (Long) f[3]});
        }
        Map<Long, List<AdjuntoDTO>> adjuntos = adjuntosPorAviso(ids);
        return avisos.stream().map(a -> {
            long[] s = stats.getOrDefault(a.getId(), new long[3]);
            return AvisoDTO.enviado(a, adjuntos.getOrDefault(a.getId(), List.of()), s[0], s[1], s[2]);
        }).toList();
    }

    /** Quién lo leyó y quién completó lo pedido (solo el autor). */
    public List<DestinatarioDTO> destinatarios(Long avisoId) {
        Aviso aviso = propio(avisoId);
        return destinatarioRepository.findByAvisoIdOrderByUsuarioNombre(aviso.getId()).stream()
                .map(DestinatarioDTO::de).toList();
    }

    /** Retira un aviso: deja de verse, se borran sus archivos y sus notificaciones. */
    @Transactional
    public void eliminar(Long avisoId) {
        borrar(propio(avisoId));
    }

    /** Plazo de conservación cumplido (TareasComunicacion). */
    @Transactional
    public void eliminarPorRetencion(Aviso aviso) {
        borrar(aviso);
    }

    private void borrar(Aviso aviso) {
        adjuntoService.eliminar(adjuntoRepository.findByAvisoId(aviso.getId()));
        notificacionApi.deleteByEnlace(enlace(aviso.getId()));
        destinatarioRepository.deleteAll(destinatarioRepository.findByAvisoIdOrderByUsuarioNombre(aviso.getId()));
        avisoRepository.delete(aviso);
    }

    // ─── Quien recibe ────────────────────────────────────────────────────────

    public List<AvisoDTO> recibidos() {
        List<AvisoDestinatario> recibidos = destinatarioRepository
                .findByUsuarioIdOrderByAvisoCreadoEnDesc(controlAcceso.actual().getId());
        Map<Long, List<AdjuntoDTO>> adjuntos = adjuntosPorAviso(recibidos.stream().map(d -> d.getAviso().getId()).toList());
        return recibidos.stream()
                .map(d -> AvisoDTO.recibido(d, adjuntos.getOrDefault(d.getAviso().getId(), List.of()))).toList();
    }

    public long noLeidos() {
        return destinatarioRepository.countByUsuarioIdAndLeidoEnIsNull(controlAcceso.actual().getId());
    }

    /** Marca el aviso como leído (y su notificación, para que la campana no lo siga contando). */
    @Transactional
    public void marcarLeido(Long avisoId) {
        AvisoDestinatario d = recibido(avisoId);
        if (d.getLeidoEn() == null) {
            d.setLeidoEn(LocalDateTime.now());
            destinatarioRepository.save(d);
        }
        var notificaciones = notificacionApi.findByUsuarioIdAndEnlaceAndLeidaFalse(d.getUsuario().getId(), enlace(avisoId));
        notificaciones.forEach(n -> n.setLeida(true));
        notificacionApi.saveAll(notificaciones);
    }

    /** El estudiante marca como hecho (o deshace) lo que pedía el aviso. */
    @Transactional
    public AvisoDTO marcarCompletado(Long avisoId, boolean hecho) {
        AvisoDestinatario d = recibido(avisoId);
        if (!Boolean.TRUE.equals(d.getAviso().getRequiereAccion())) {
            throw new BadRequestException("Este aviso no pide ninguna acción");
        }
        if (d.getLeidoEn() == null) d.setLeidoEn(LocalDateTime.now());
        d.setCompletadoEn(hecho ? LocalDateTime.now() : null);
        destinatarioRepository.save(d);
        return AvisoDTO.recibido(d, adjuntosPorAviso(List.of(avisoId)).getOrDefault(avisoId, List.of()));
    }

    // ─── Reglas ──────────────────────────────────────────────────────────────

    private List<AlcanceAviso> alcancesDe(Usuario u) {
        if (u.getRol() == null) return List.of();
        if (u.getRol().esCoordinacion()) {
            return List.of(AlcanceAviso.SELECCION, AlcanceAviso.CARRERA, AlcanceAviso.INSTITUCION,
                    AlcanceAviso.EMPRESAS, AlcanceAviso.SUPERVISORES);
        }
        if (u.getRol() == Rol.EMPRESA) {
            return List.of(AlcanceAviso.SELECCION, AlcanceAviso.PRACTICANTES, AlcanceAviso.SUPERVISORES);
        }
        if (u.getRol() == Rol.SUPERVISOR_EMPRESA) return List.of(AlcanceAviso.SELECCION, AlcanceAviso.PRACTICANTES);
        return List.of();
    }

    /**
     * A quién puede escribir cada rol:
     *  - coordinación: estudiantes activos y verificados, cuentas de empresa y supervisores activos de su institución;
     *  - empresa: sus practicantes con práctica aprobada o en curso y los supervisores activos de su empresa;
     *  - supervisor: los practicantes que tiene asignados.
     */
    private List<Usuario> personasPosibles(Usuario u) {
        if (u.getRol() == null) return List.of();
        if (u.getRol().esCoordinacion()) {
            List<Usuario> personas = new ArrayList<>(usuarioApi.findByRolAndActivoTrueOrderByNombre(Rol.ESTUDIANTE).stream()
                    .filter(e -> Boolean.TRUE.equals(e.getEmailVerificado())).toList());
            personas.addAll(usuarioApi.findByRolAndActivoTrueOrderByNombre(Rol.EMPRESA));
            personas.addAll(usuarioApi.findByRolAndActivoTrueOrderByNombre(Rol.SUPERVISOR_EMPRESA));
            return personas;
        }
        List<Usuario> personas = new ArrayList<>(practicantesDe(u));
        if (u.getRol() == Rol.EMPRESA && u.getEmpresa() != null) {
            usuarioApi.findByEmpresaIdAndRol(u.getEmpresa().getId(), Rol.SUPERVISOR_EMPRESA).stream()
                    .filter(s -> Boolean.TRUE.equals(s.getActivo()))
                    .sorted(Comparator.comparing(Usuario::getNombre, String.CASE_INSENSITIVE_ORDER))
                    .forEach(personas::add);
        }
        return personas;
    }

    private static List<Usuario> conRol(List<Usuario> personas, Rol rol) {
        return personas.stream().filter(p -> p.getRol() == rol).toList();
    }

    /** Practicantes de la empresa (o asignados al supervisor) con práctica aprobada o en curso. */
    private List<Usuario> practicantesDe(Usuario u) {
        List<Solicitud> practicas = switch (u.getRol()) {
            case EMPRESA -> u.getEmpresa() == null ? List.of() : solicitudApi.findByEmpresaId(u.getEmpresa().getId());
            case SUPERVISOR_EMPRESA -> solicitudApi.findBySupervisorId(u.getId());
            default -> List.of();
        };
        Map<Long, Usuario> unicos = new TreeMap<>();
        practicas.stream().filter(s -> PRACTICA_ACTIVA.contains(s.getEstado()))
                .map(Solicitud::getEstudiante).filter(e -> Boolean.TRUE.equals(e.getActivo()))
                .forEach(e -> unicos.putIfAbsent(e.getId(), e));
        return unicos.values().stream().sorted(Comparator.comparing(Usuario::getNombre, String.CASE_INSENSITIVE_ORDER)).toList();
    }

    private Aviso propio(Long avisoId) {
        Aviso aviso = avisoRepository.findById(avisoId)
                .orElseThrow(() -> new ResourceNotFoundException("Aviso no encontrado"));
        if (!aviso.getAutor().getId().equals(controlAcceso.actual().getId())) {
            throw new UnauthorizedException("Solo quien envió el aviso puede hacerlo");
        }
        return aviso;
    }

    private AvisoDestinatario recibido(Long avisoId) {
        return destinatarioRepository.findByAvisoIdAndUsuarioId(avisoId, controlAcceso.actual().getId())
                .orElseThrow(() -> new ResourceNotFoundException("Aviso no encontrado"));
    }

    private Map<Long, List<AdjuntoDTO>> adjuntosPorAviso(List<Long> avisoIds) {
        if (avisoIds.isEmpty()) return Map.of();
        return adjuntoRepository.findByAvisoIdIn(avisoIds).stream().collect(Collectors.groupingBy(
                a -> a.getAviso().getId(), Collectors.mapping(AdjuntoDTO::de, Collectors.toList())));
    }

    private void enviarCorreos(Aviso aviso, List<Usuario> destinatarios) {
        String autor = aviso.getAutor().getNombre();
        String limite = aviso.getFechaLimite() != null ? aviso.getFechaLimite().toString() : null;
        for (Usuario u : destinatarios) {
            try {
                emailService.enviarAviso(u.getEmail(), u.getNombre(), autor, aviso.getTitulo(),
                        extracto(aviso.getCuerpo(), 600), limite);
            } catch (Exception e) {
                log.warn("No se pudo encolar el correo del aviso {}: {}", aviso.getId(), e.getMessage());
            }
        }
    }

    static String enlace(Long avisoId) {
        return "avisos?aviso=" + avisoId;
    }

    static String extracto(String texto, int max) {
        String limpio = texto.strip();
        return limpio.length() <= max ? limpio : limpio.substring(0, max - 1) + "…";
    }

    // Los títulos van en el asunto del correo y en notificaciones: una sola línea
    private static String unaLinea(String texto) {
        return texto.replaceAll("[\\r\\n\\t]+", " ").strip();
    }
}
