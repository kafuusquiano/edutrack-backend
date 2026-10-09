package com.edutrack.modules.privacidad.service;
// Derechos ARCO (Ley 29733): el titular descarga sus datos y puede eliminar su cuenta
import com.edutrack.shared.exception.BadRequestException;
import com.edutrack.shared.service.AlmacenamientoArchivos;
import com.edutrack.shared.service.EmailService;
import com.edutrack.modules.auditoria.api.LogAuditoriaApi;
import com.edutrack.modules.auditoria.service.AuditoriaService;
import com.edutrack.modules.comunicacion.api.AvisoDestinatarioApi;
import com.edutrack.modules.comunicacion.api.AvisoApi;
import com.edutrack.modules.comunicacion.api.ConversacionLecturaApi;
import com.edutrack.modules.comunicacion.api.MensajeApi;
import com.edutrack.modules.constancia.api.ConstanciaApi;
import com.edutrack.modules.curriculum.api.CurriculumApi;
import com.edutrack.modules.documento.api.DocumentoApi;
import com.edutrack.modules.evaluacion.api.EvaluacionApi;
import com.edutrack.modules.horas.api.RegistroHorasApi;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.api.NotificacionApi;
import com.edutrack.modules.seguimiento.api.InformeSemanalApi;
import com.edutrack.modules.seguimiento.api.PlanPracticaApi;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.api.SolicitudApi;
import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.usuario.api.CodigoVerificacionApi;
import com.edutrack.modules.usuario.api.UsuarioApi;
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

    private final UsuarioApi             usuarioApi;
    private final SolicitudApi           solicitudApi;
    private final RegistroHorasApi       horasApi;
    private final DocumentoApi           documentoApi;
    private final EvaluacionApi          evaluacionApi;
    private final PlanPracticaApi        planApi;
    private final InformeSemanalApi      informeApi;
    private final ConstanciaApi          constanciaApi;
    private final CurriculumApi          curriculumApi;
    private final AvisoApi               avisoApi;
    private final AvisoDestinatarioApi   destinatarioApi;
    private final MensajeApi             mensajeApi;
    private final ConversacionLecturaApi lecturaApi;
    private final NotificacionApi        notificacionApi;
    private final CodigoVerificacionApi  codigoApi;
    private final LogAuditoriaApi        logApi;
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

        curriculumApi.findByUsuarioId(u.getId()).ifPresent(cv -> datos.put("cv", mapa(
                "archivo", cv.getNombreArchivo(), "subidoEn", cv.getSubidoEn(),
                "visibleParaEmpresas", cv.getVisibleEmpresas(), "consentimientoEn", cv.getConsentimientoEn())));

        if (u.getRol() == Rol.ESTUDIANTE) {
            List<Map<String, Object>> practicas = new ArrayList<>();
            for (Solicitud s : solicitudApi.findByEstudianteId(u.getId())) {
                Map<String, Object> p = mapa("id", s.getId(), "empresa", s.getEmpresa().getNombre(),
                        "estado", s.getEstado(), "fechaInicio", s.getFechaInicio(), "fechaFin", s.getFechaFin(),
                        "descripcion", s.getDescripcion(), "motivoEstado", s.getMotivoEstado());
                p.put("horas", horasApi.findBySolicitudIdOrderByFechaDescIdDesc(s.getId()).stream()
                        .map(h -> mapa("fecha", h.getFecha(), "horas", h.getHoras(), "descripcion", h.getDescripcion(),
                                "estado", h.getEstado(), "comentarioRevision", h.getComentarioRevision())).toList());
                p.put("documentos", documentoApi.findBySolicitudId(s.getId()).stream()
                        .map(d -> mapa("tipo", d.getTipo(), "nombre", d.getNombre(), "subidoEn", d.getFechaSubida())).toList());
                p.put("evaluaciones", evaluacionApi.findBySolicitudId(s.getId()).stream()
                        .map(e -> mapa("tipo", e.getTipo(), "promedio", e.getPuntajePromedio(), "comentario", e.getComentario(),
                                "fecha", e.getCreadoEn())).toList());
                planApi.findBySolicitudId(s.getId()).ifPresent(pl -> p.put("plan", mapa(
                        "objetivos", pl.getObjetivos(), "actividades", pl.getActividades(), "estado", pl.getEstado())));
                p.put("bitacora", informeApi.findBySolicitudIdOrderBySemanaInicioDesc(s.getId()).stream()
                        .map(i -> mapa("semana", i.getSemanaInicio(), "actividades", i.getActividades(),
                                "aprendizajes", i.getAprendizajes(), "dificultades", i.getDificultades(),
                                "comentario", i.getComentario())).toList());
                constanciaApi.findBySolicitudId(s.getId()).ifPresent(c -> p.put("constancia", mapa(
                        "codigo", c.getCodigo(), "horas", c.getHorasAprobadas(), "emitidaEn", c.getEmitidaEn(),
                        "anulada", c.isAnulada())));
                practicas.add(p);
            }
            datos.put("practicas", practicas);
            datos.put("avisosRecibidos", destinatarioApi.findByUsuarioIdOrderByAvisoCreadoEnDesc(u.getId()).stream()
                    .map(d -> mapa("titulo", d.getAviso().getTitulo(), "de", d.getAviso().getAutor().getNombre(),
                            "fecha", d.getAviso().getCreadoEn(), "leidoEn", d.getLeidoEn(), "completadoEn", d.getCompletadoEn()))
                    .toList());
        } else {
            datos.put("avisosEnviados", avisoApi.findByAutorIdOrderByCreadoEnDesc(u.getId()).stream()
                    .map(a -> mapa("titulo", a.getTitulo(), "cuerpo", a.getCuerpo(), "para", a.getAlcanceDetalle(),
                            "fecha", a.getCreadoEn())).toList());
        }

        datos.put("mensajesEscritos", mensajeApi.findByAutorIdOrderByIdAsc(u.getId()).stream()
                .filter(m -> m.getEliminadoEn() == null)
                .map(m -> mapa("fecha", m.getCreadoEn(), "practica", m.getConversacion().getSolicitud().getId(),
                        "canal", m.getConversacion().getCanal(), "texto", m.getTexto())).toList());
        datos.put("notificaciones", notificacionApi.findByUsuarioId(u.getId()).stream()
                .map(n -> mapa("titulo", n.getTitulo(), "mensaje", n.getMensaje(), "fecha", n.getCreadoEn(), "leida", n.getLeida()))
                .toList());
        datos.put("actividad", logApi.findByUsuarioOrderByFechaDesc(u.getEmail()).stream()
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
        codigoApi.invalidarCodigos(u.getEmail(), TIPO_ELIMINAR);
        String codigo = String.format("%06d", new SecureRandom().nextInt(1_000_000));
        codigoApi.save(CodigoVerificacion.builder().email(u.getEmail()).codigo(codigo).tipo(TIPO_ELIMINAR)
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
        Usuario u = usuarioApi.findById(controlAcceso.actual().getId()).orElseThrow();
        verificarQueSePuedeEliminar(u);
        String email = u.getEmail();
        verificador.validarYConsumir(email, TIPO_ELIMINAR, codigo, "Solicita uno nuevo.");
        String alias = "cuenta-eliminada-" + u.getId();

        // Archivos con datos personales
        curriculumApi.findByUsuarioId(u.getId()).ifPresent(cv -> {
            almacenamiento.eliminarPrivado(cv.getPublicId());
            curriculumApi.delete(cv);
        });
        if (u.getFotoPerfil() != null && u.getFotoPerfil().contains("cloudinary")) almacenamiento.eliminarFotoPerfil(u.getId());

        // Lo que solo servía al titular
        notificacionApi.deleteAll(notificacionApi.findByUsuarioId(u.getId()));
        lecturaApi.deleteAll(lecturaApi.findByUsuarioId(u.getId()));
        codigoApi.deleteAll(codigoApi.findByEmail(email));
        logApi.anonimizar(email, alias);

        if (u.getRol() == Rol.SUPERVISOR_EMPRESA) {
            List<Solicitud> asignadas = solicitudApi.findBySupervisorId(u.getId());
            asignadas.forEach(s -> s.setSupervisor(null));
            solicitudApi.saveAll(asignadas);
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
        usuarioApi.save(u);
        auditoriaService.registrarEnInstitucion(alias, "ELIMINAR_CUENTA", "Privacidad",
                "Cuenta eliminada a pedido del titular (datos personales anonimizados)", u.getInstitucionId());
        log.info("Cuenta {} eliminada a pedido del titular", u.getId());
    }

    /** Lo que impide eliminar la cuenta sin dejar a otros sin poder trabajar. */
    private void verificarQueSePuedeEliminar(Usuario u) {
        switch (u.getRol()) {
            case ESTUDIANTE -> {
                if (solicitudApi.existsByEstudianteIdAndEstadoIn(u.getId(), EN_PROCESO)) {
                    throw new BadRequestException("Tienes una práctica pendiente o en curso: pide a tu coordinación que "
                            + "la cancele antes de eliminar tu cuenta");
                }
            }
            case EMPRESA -> {
                boolean otroAdmin = u.getEmpresa() != null && usuarioApi
                        .countByEmpresaIdAndRolAndActivoTrueAndIdNot(u.getEmpresa().getId(), Rol.EMPRESA, u.getId()) > 0;
                if (!otroAdmin && u.getEmpresa() != null
                        && solicitudApi.existsByEmpresaIdAndEstadoIn(u.getEmpresa().getId(), EN_PROCESO)) {
                    throw new BadRequestException("Eres el único administrador de tu empresa y tiene prácticas en proceso: "
                            + "contacta a la coordinación antes de eliminar tu cuenta");
                }
            }
            case ADMIN_INSTITUCION -> {
                if (usuarioApi.countByInstitucionIdAndRolAndActivoTrueAndIdNot(
                        u.getInstitucionId(), Rol.ADMIN_INSTITUCION, u.getId()) == 0) {
                    throw new BadRequestException("Eres el único administrador de tu institución: invita a otro antes de eliminar tu cuenta");
                }
            }
            case PLATAFORMA -> {
                if (usuarioApi.countByRolAndActivoTrueAndIdNot(Rol.PLATAFORMA, u.getId()) == 0) {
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
