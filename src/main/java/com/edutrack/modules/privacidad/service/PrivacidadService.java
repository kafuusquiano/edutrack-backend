package com.edutrack.modules.privacidad.service;
// Derechos ARCO (Ley 29733): el titular descarga sus datos y puede eliminar su cuenta
import com.edutrack.common.exception.BadRequestException;
import com.edutrack.common.service.AlmacenamientoArchivos;
import com.edutrack.common.service.EmailService;
import com.edutrack.modules.auditoria.repository.LogAuditoriaRepository;
import com.edutrack.modules.auditoria.service.AuditoriaService;
import com.edutrack.modules.comunicacion.repository.AvisoDestinatarioRepository;
import com.edutrack.modules.comunicacion.repository.AvisoRepository;
import com.edutrack.modules.comunicacion.repository.ConversacionLecturaRepository;
import com.edutrack.modules.comunicacion.repository.MensajeRepository;
import com.edutrack.modules.constancia.repository.ConstanciaRepository;
import com.edutrack.modules.curriculum.repository.CurriculumRepository;
import com.edutrack.modules.documento.repository.DocumentoRepository;
import com.edutrack.modules.evaluacion.repository.EvaluacionRepository;
import com.edutrack.modules.horas.repository.RegistroHorasRepository;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.seguimiento.repository.InformeSemanalRepository;
import com.edutrack.modules.seguimiento.repository.PlanPracticaRepository;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.repository.SolicitudRepository;
import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.repository.CodigoVerificacionRepository;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
import com.edutrack.security.ControlAcceso;
import com.edutrack.security.LimitadorIntentos;
import com.edutrack.security.VerificadorCodigos;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
@Slf4j
public class PrivacidadService {

    public static final String TIPO_ELIMINAR = "ELIMINAR_CUENTA";
    private static final Set<EstadoSolicitud> EN_PROCESO =
            EnumSet.of(EstadoSolicitud.PENDIENTE, EstadoSolicitud.APROBADA, EstadoSolicitud.EN_CURSO);

    private final UsuarioRepository             usuarioRepository;
    private final SolicitudRepository           solicitudRepository;
    private final RegistroHorasRepository       horasRepository;
    private final DocumentoRepository           documentoRepository;
    private final EvaluacionRepository          evaluacionRepository;
    private final PlanPracticaRepository        planRepository;
    private final InformeSemanalRepository      informeRepository;
    private final ConstanciaRepository          constanciaRepository;
    private final CurriculumRepository          curriculumRepository;
    private final AvisoRepository               avisoRepository;
    private final AvisoDestinatarioRepository   destinatarioRepository;
    private final MensajeRepository             mensajeRepository;
    private final ConversacionLecturaRepository lecturaRepository;
    private final NotificacionRepository        notificacionRepository;
    private final CodigoVerificacionRepository  codigoRepository;
    private final LogAuditoriaRepository        logRepository;
    private final AuditoriaService              auditoriaService;
    private final InstitucionService            institucionService;
    private final AlmacenamientoArchivos        almacenamiento;
    private final EmailService                  emailService;
    private final PasswordEncoder               passwordEncoder;
    private final VerificadorCodigos            verificador;
    private final LimitadorIntentos             limitador;
    private final ControlAcceso                 controlAcceso;

    // ─── Acceso: descargar mis datos ─────────────────────────────────────────

    /** Todos los datos personales del titular en un documento estructurado (los archivos se descargan en la app). */
    public Map<String, Object> exportar() {
        Usuario u = controlAcceso.actual();
        Map<String, Object> datos = new LinkedHashMap<>();
        datos.put("generadoEn", LocalDateTime.now());
        datos.put("nota", "Copia de tus datos personales en EduTrack (Ley N.° 29733). Los archivos (CV, documentos, "
                + "adjuntos) no se incluyen: puedes descargarlos desde la plataforma.");

        Map<String, Object> cuenta = new LinkedHashMap<>();
        cuenta.put("nombre", u.getNombre());
        cuenta.put("email", u.getEmail());
        cuenta.put("rol", u.getRol());
        cuenta.put("institucion", institucionService.getById(u.getInstitucionId()).getNombre());
        cuenta.put("carrera", u.getCarrera());
        cuenta.put("ciclo", u.getCiclo());
        cuenta.put("ruc", u.getRuc());
        cuenta.put("sector", u.getSector());
        cuenta.put("empresa", u.getEmpresa() != null ? u.getEmpresa().getNombre() : null);
        cuenta.put("fotoPerfil", u.getFotoPerfil());
        cuenta.put("inicioDeSesion", u.getProveedor());
        cuenta.put("verificacionEnDosPasos", u.getDosFactores());
        cuenta.put("creadaEn", u.getCreadoEn());
        datos.put("cuenta", cuenta);

        curriculumRepository.findByUsuarioId(u.getId()).ifPresent(cv -> datos.put("cv", mapa(
                "archivo", cv.getNombreArchivo(), "subidoEn", cv.getSubidoEn(),
                "visibleParaEmpresas", cv.getVisibleEmpresas(), "consentimientoEn", cv.getConsentimientoEn())));

        if (u.getRol() == Rol.ESTUDIANTE) {
            List<Map<String, Object>> practicas = new ArrayList<>();
            for (Solicitud s : solicitudRepository.findByEstudianteId(u.getId())) {
                Map<String, Object> p = mapa("id", s.getId(), "empresa", s.getEmpresa().getNombre(),
                        "estado", s.getEstado(), "fechaInicio", s.getFechaInicio(), "fechaFin", s.getFechaFin(),
                        "descripcion", s.getDescripcion(), "motivoEstado", s.getMotivoEstado());
                p.put("horas", horasRepository.findBySolicitudIdOrderByFechaDescIdDesc(s.getId()).stream()
                        .map(h -> mapa("fecha", h.getFecha(), "horas", h.getHoras(), "descripcion", h.getDescripcion(),
                                "estado", h.getEstado(), "comentarioRevision", h.getComentarioRevision())).toList());
                p.put("documentos", documentoRepository.findBySolicitudId(s.getId()).stream()
                        .map(d -> mapa("tipo", d.getTipo(), "nombre", d.getNombre(), "subidoEn", d.getFechaSubida())).toList());
                p.put("evaluaciones", evaluacionRepository.findBySolicitudId(s.getId()).stream()
                        .map(e -> mapa("tipo", e.getTipo(), "promedio", e.getPuntajePromedio(), "comentario", e.getComentario(),
                                "fecha", e.getCreadoEn())).toList());
                planRepository.findBySolicitudId(s.getId()).ifPresent(pl -> p.put("plan", mapa(
                        "objetivos", pl.getObjetivos(), "actividades", pl.getActividades(), "estado", pl.getEstado())));
                p.put("bitacora", informeRepository.findBySolicitudIdOrderBySemanaInicioDesc(s.getId()).stream()
                        .map(i -> mapa("semana", i.getSemanaInicio(), "actividades", i.getActividades(),
                                "aprendizajes", i.getAprendizajes(), "dificultades", i.getDificultades(),
                                "comentario", i.getComentario())).toList());
                constanciaRepository.findBySolicitudId(s.getId()).ifPresent(c -> p.put("constancia", mapa(
                        "codigo", c.getCodigo(), "horas", c.getHorasAprobadas(), "emitidaEn", c.getEmitidaEn(),
                        "anulada", c.isAnulada())));
                practicas.add(p);
            }
            datos.put("practicas", practicas);
            datos.put("avisosRecibidos", destinatarioRepository.findByUsuarioIdOrderByAvisoCreadoEnDesc(u.getId()).stream()
                    .map(d -> mapa("titulo", d.getAviso().getTitulo(), "de", d.getAviso().getAutor().getNombre(),
                            "fecha", d.getAviso().getCreadoEn(), "leidoEn", d.getLeidoEn(), "completadoEn", d.getCompletadoEn()))
                    .toList());
        } else {
            datos.put("avisosEnviados", avisoRepository.findByAutorIdOrderByCreadoEnDesc(u.getId()).stream()
                    .map(a -> mapa("titulo", a.getTitulo(), "cuerpo", a.getCuerpo(), "para", a.getAlcanceDetalle(),
                            "fecha", a.getCreadoEn())).toList());
        }

        datos.put("mensajesEscritos", mensajeRepository.findByAutorIdOrderByIdAsc(u.getId()).stream()
                .filter(m -> m.getEliminadoEn() == null)
                .map(m -> mapa("fecha", m.getCreadoEn(), "practica", m.getConversacion().getSolicitud().getId(),
                        "canal", m.getConversacion().getCanal(), "texto", m.getTexto())).toList());
        datos.put("notificaciones", notificacionRepository.findByUsuarioId(u.getId()).stream()
                .map(n -> mapa("titulo", n.getTitulo(), "mensaje", n.getMensaje(), "fecha", n.getCreadoEn(), "leida", n.getLeida()))
                .toList());
        datos.put("actividad", logRepository.findByUsuarioOrderByFechaDesc(u.getEmail()).stream()
                .map(l -> mapa("fecha", l.getFecha(), "accion", l.getAccion(), "detalle", l.getDetalle(), "ip", l.getIp()))
                .toList());
        auditoriaService.registrarEnInstitucion(u.getEmail(), "EXPORTAR_DATOS", "Privacidad",
                "El titular descargó sus datos", u.getInstitucionId());
        return datos;
    }

    // ─── Cancelación: eliminar mi cuenta ─────────────────────────────────────

    /** Envía el código de confirmación (y avisa ya si algo impide eliminar la cuenta). */
    @Transactional
    public void solicitarEliminacion() {
        Usuario u = controlAcceso.actual();
        verificarQueSePuedeEliminar(u);
        limitador.verificar("codigos:email:" + u.getEmail(), 5, Duration.ofHours(1),
                "Ya enviamos varios códigos a este correo. Espera una hora antes de pedir otro.");
        codigoRepository.invalidarCodigos(u.getEmail(), TIPO_ELIMINAR);
        String codigo = String.format("%06d", new SecureRandom().nextInt(1_000_000));
        codigoRepository.save(CodigoVerificacion.builder().email(u.getEmail()).codigo(codigo).tipo(TIPO_ELIMINAR)
                .usado(false).expiraEn(LocalDateTime.now().plusMinutes(15)).build());
        try {
            emailService.enviarCodigoEliminacion(u.getEmail(), u.getNombre(), codigo);
        } catch (Exception e) {
            log.warn("No se pudo encolar el código de eliminación: {}", e.getMessage());
        }
    }

    /**
     * Elimina la cuenta: los datos personales se anonimizan y se borran el CV y la foto.
     * Los registros académicos de las prácticas (horas, evaluaciones, documentos) los conserva la institución
     * con el autor anonimizado, durante los plazos de su política.
     */
    @Transactional
    public void eliminarCuenta(String codigo) {
        Usuario u = usuarioRepository.findById(controlAcceso.actual().getId()).orElseThrow();
        verificarQueSePuedeEliminar(u);
        String email = u.getEmail();
        verificador.validarYConsumir(email, TIPO_ELIMINAR, codigo, "Solicita uno nuevo.");
        String alias = "cuenta-eliminada-" + u.getId();

        // Archivos con datos personales
        curriculumRepository.findByUsuarioId(u.getId()).ifPresent(cv -> {
            almacenamiento.eliminarPrivado(cv.getPublicId());
            curriculumRepository.delete(cv);
        });
        if (u.getFotoPerfil() != null && u.getFotoPerfil().contains("cloudinary")) almacenamiento.eliminarFotoPerfil(u.getId());

        // Lo que solo servía al titular
        notificacionRepository.deleteAll(notificacionRepository.findByUsuarioId(u.getId()));
        lecturaRepository.deleteAll(lecturaRepository.findByUsuarioId(u.getId()));
        codigoRepository.deleteAll(codigoRepository.findByEmail(email));
        logRepository.anonimizar(email, alias);

        if (u.getRol() == Rol.SUPERVISOR_EMPRESA) {
            List<Solicitud> asignadas = solicitudRepository.findBySupervisorId(u.getId());
            asignadas.forEach(s -> s.setSupervisor(null));
            solicitudRepository.saveAll(asignadas);
        }
        if (u.getEmpresa() != null && email.equalsIgnoreCase(u.getEmpresa().getContactoEmail())) {
            u.getEmpresa().setContactoEmail(null);
            u.getEmpresa().setContactoNombre(null);
        }

        u.setNombre("Cuenta eliminada");
        u.setEmail(alias + "@cuentas-eliminadas.edutrack.invalid");
        u.setPassword(passwordEncoder.encode(UUID.randomUUID().toString()));
        u.setFotoPerfil(null);
        u.setRuc(null);
        u.setSector(null);
        u.setActivo(false);
        u.setEmailVerificado(false);
        u.setDosFactores(false);
        u.setProveedor("LOCAL");
        u.setPasswordCambiadoEn(LocalDateTime.now());   // cierra todas sus sesiones
        u.setEliminadoEn(LocalDateTime.now());
        usuarioRepository.save(u);
        auditoriaService.registrarEnInstitucion(alias, "ELIMINAR_CUENTA", "Privacidad",
                "Cuenta eliminada a pedido del titular (datos personales anonimizados)", u.getInstitucionId());
        log.info("Cuenta {} eliminada a pedido del titular", u.getId());
    }

    /** Lo que impide eliminar la cuenta sin dejar a otros sin poder trabajar. */
    private void verificarQueSePuedeEliminar(Usuario u) {
        switch (u.getRol()) {
            case ESTUDIANTE -> {
                if (solicitudRepository.existsByEstudianteIdAndEstadoIn(u.getId(), EN_PROCESO)) {
                    throw new BadRequestException("Tienes una práctica pendiente o en curso: pide a tu coordinación que "
                            + "la cancele antes de eliminar tu cuenta");
                }
            }
            case EMPRESA -> {
                boolean otroAdmin = u.getEmpresa() != null && usuarioRepository
                        .countByEmpresaIdAndRolAndActivoTrueAndIdNot(u.getEmpresa().getId(), Rol.EMPRESA, u.getId()) > 0;
                if (!otroAdmin && u.getEmpresa() != null
                        && solicitudRepository.existsByEmpresaIdAndEstadoIn(u.getEmpresa().getId(), EN_PROCESO)) {
                    throw new BadRequestException("Eres el único administrador de tu empresa y tiene prácticas en proceso: "
                            + "contacta a la coordinación antes de eliminar tu cuenta");
                }
            }
            case ADMIN_INSTITUCION -> {
                if (usuarioRepository.countByInstitucionIdAndRolAndActivoTrueAndIdNot(
                        u.getInstitucionId(), Rol.ADMIN_INSTITUCION, u.getId()) == 0) {
                    throw new BadRequestException("Eres el único administrador de tu institución: invita a otro antes de eliminar tu cuenta");
                }
            }
            case PLATAFORMA -> {
                if (usuarioRepository.countByRolAndActivoTrueAndIdNot(Rol.PLATAFORMA, u.getId()) == 0) {
                    throw new BadRequestException("Eres la única cuenta de plataforma");
                }
            }
            case COORDINADOR, SUPERVISOR_EMPRESA -> { }
        }
    }

    private static Map<String, Object> mapa(Object... claveValor) {
        Map<String, Object> m = new LinkedHashMap<>();
        for (int i = 0; i < claveValor.length; i += 2) m.put((String) claveValor[i], claveValor[i + 1]);
        return m;
    }
}
