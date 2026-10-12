package com.edutrack.modules.notificacion.service;

import com.edutrack.shared.service.EmailService;
import com.edutrack.shared.exception.UnauthorizedException;
import com.edutrack.shared.exception.ResourceNotFoundException;
import com.edutrack.modules.notificacion.dto.NotificacionDTO;
import java.util.Map;
import java.util.List;
import java.util.Collection;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.shared.realtime.EventosTiempoReal;
import com.edutrack.modules.notificacion.entity.Notificacion;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.api.UsuarioApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
@Slf4j
public class NotificacionService {

    private final EmailService           emailService;
    private final NotificacionRepository notificacionRepository;
    private final UsuarioApi      usuarioApi;
    private final EventosTiempoReal      eventos;

    public void notificarCambioEstado(Solicitud solicitud) {
        try {
            String email   = solicitud.getEstudiante().getEmail();
            String nombre  = solicitud.getEstudiante().getNombre();
            String estado  = solicitud.getEstado().name();
            String empresa = solicitud.getEmpresa().getNombre();

            emailService.enviarNotificacionSolicitud(email, nombre, estado, empresa, solicitud.getMotivoEstado());

            // Estado en palabras ("en curso"), no el nombre interno ("EN_CURSO")
            String estadoTexto = estado.replace('_', ' ').toLowerCase();
            guardar(
                solicitud.getEstudiante().getId(),
                "Solicitud actualizada",
                "Tu solicitud en " + empresa + " cambió a estado: " + estadoTexto,
                "INFO"
            );
        } catch (Exception e) {
            log.warn("No se pudo notificar cambio de estado: {}", e.getMessage());
        }
    }

    public void notificarHorasCompletas(String email, String nombre, Long usuarioId) {
        try {
            emailService.enviarHorasCompletas(email, nombre);

            guardar(usuarioId,
                "¡Horas completadas!",
                "Has completado las horas mínimas requeridas. ¡Felicitaciones!",
                "EXITO");
        } catch (Exception e) {
            log.warn("No se pudo notificar horas completas: {}", e.getMessage());
        }
    }

    /** Ruta del frontend según el rol de quien recibe el correo (los correos llevan enlaces directos). */
    private static String rutaRol(Usuario u) {
        return switch (u.getRol()) {
            case ESTUDIANTE -> "/estudiante";
            case EMPRESA -> "/empresa";
            case SUPERVISOR_EMPRESA -> "/supervisor";
            default -> "/coordinador";
        };
    }

    /**
     * Horas completas: a cada encargado (empresa y supervisor) campana y correo con enlace a Practicantes, donde
     * la finalizan; a coordinación, solo la campana (no finaliza, pero sigue la práctica).
     */
    public void notificarPracticaLista(Solicitud s, int aprobadas, int requeridas,
                                       List<Usuario> encargados, List<Usuario> coordinacion) {
        String estudiante = s.getEstudiante().getNombre();
        for (Usuario u : encargados) {
            try {
                guardarSiNoPendiente(u.getId(), "Práctica lista para finalizar",
                        estudiante + " completó sus " + requeridas + " horas aprobadas. Finaliza su práctica para emitir la constancia.",
                        "EXITO", "practicantes?solicitud=" + s.getId());
                emailService.enviarPracticaListaParaFinalizar(u.getEmail(), u.getNombre(), estudiante, aprobadas, requeridas,
                        rutaRol(u) + "/practicantes?solicitud=" + s.getId());
            } catch (Exception e) {
                log.warn("No se pudo avisar horas completas a un encargado: {}", e.getMessage());
            }
        }
        for (Usuario u : coordinacion) {
            guardarSiNoPendiente(u.getId(), "Horas completas",
                    estudiante + " completó sus horas en " + s.getEmpresa().getNombre() + ". La empresa ya puede finalizar la práctica.",
                    "INFO", "practicas?solicitud=" + s.getId());
        }
    }

    /**
     * Práctica finalizada: al estudiante, correo con el detalle (quién, cuándo, horas, nota); a coordinación y al otro
     * encargado, la campana. La notificación de constancia lista del estudiante la crea el módulo constancia.
     */
    public void notificarPracticaFinalizada(Solicitud s, Usuario quien, String rolQuien, String nota, int horas,
                                            List<Usuario> otrosEncargados, List<Usuario> coordinacion) {
        Usuario est = s.getEstudiante();
        String base = "/estudiante/seguimiento?solicitud=" + s.getId();
        try {
            emailService.enviarPracticaFinalizada(est.getEmail(), est.getNombre(), quien.getNombre(), rolQuien,
                    s.getEmpresa().getNombre(), s.getFechaInicio(), s.getFechaFin(), s.getFinalizadaEn().toLocalDate(),
                    horas, nota, base + "&pestana=constancia", "/estudiante/evaluaciones");
        } catch (Exception e) {
            log.warn("No se pudo enviar el correo de práctica finalizada: {}", e.getMessage());
        }
        String mensaje = quien.getNombre() + " finalizó la práctica de " + est.getNombre() + " en "
                + s.getEmpresa().getNombre() + ". La constancia ya está emitida.";
        for (Usuario u : otrosEncargados) {
            guardar(u.getId(), "Práctica finalizada", mensaje, "EXITO", "practicantes?solicitud=" + s.getId());
        }
        for (Usuario u : coordinacion) {
            guardar(u.getId(), "Práctica finalizada", mensaje, "EXITO", "practicas?solicitud=" + s.getId() + "&pestana=constancia");
        }
    }

    /** Recordatorio de evaluación pendiente: campana y correo. */
    public void recordarEvaluacion(Usuario u, String evaluado, int dias) {
        try {
            guardar(u.getId(), "Evaluación pendiente",
                    "La práctica terminó hace " + dias + " días: falta tu evaluación de " + evaluado + ".", "ALERTA", "evaluaciones");
            emailService.enviarRecordatorioEvaluacion(u.getEmail(), u.getNombre(), evaluado, dias, rutaRol(u) + "/evaluaciones");
        } catch (Exception e) {
            log.warn("No se pudo enviar el recordatorio de evaluación: {}", e.getMessage());
        }
    }

    /** Aviso de convenio por vencer o vencido, por correo y (si usuarioId no es null) en la campana. */
    public void notificarConvenioVencimiento(String email, String nombreEmpresa, String institucion,
                                              java.time.LocalDate fechaFin, boolean vencido, boolean paraEmpresa,
                                              Long usuarioId) {
        try {
            emailService.enviarAlertaConvenio(email, nombreEmpresa, institucion, fechaFin, vencido, paraEmpresa);

            if (usuarioId != null) {
                String fecha = fechaFin.format(java.time.format.DateTimeFormatter.ofPattern("dd/MM/yyyy"));
                guardar(usuarioId,
                    vencido ? "Convenio vencido" : "Convenio por vencer",
                    "El convenio con " + nombreEmpresa + (vencido ? " venció el " : " vence el ") + fecha,
                    "ALERTA");
            }
        } catch (Exception e) {
            log.warn("No se pudo enviar alerta de vencimiento: {}", e.getMessage());
        }
    }

    // ─── Bandeja del usuario actual ──────────────────────────────────────────

    public List<NotificacionDTO> mias(String email) {
        return notificacionRepository.findByUsuarioEmailOrderByCreadoEnDesc(email).stream().map(NotificacionDTO::de).toList();
    }

    public long noLeidas(String email) {
        return notificacionRepository.countByUsuarioEmailAndLeidaFalse(email);
    }

    @Transactional
    public void marcarLeida(Long id, String email) {
        Notificacion n = notificacionRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Notificación no encontrada"));
        if (!n.getUsuario().getEmail().equals(email)) {
            throw new UnauthorizedException("Solo puedes marcar tus propias notificaciones");
        }
        n.setLeida(true);
        notificacionRepository.save(n);
    }

    @Transactional
    public void marcarTodasLeidas(String email) {
        List<Notificacion> noLeidas = notificacionRepository.findByUsuarioEmailAndLeidaFalse(email);
        noLeidas.forEach(n -> n.setLeida(true));
        notificacionRepository.saveAll(noLeidas);
    }

    // ─── Creación (la usan los demás módulos) ────────────────────────────────

    @Transactional
    public void guardar(Long usuarioId, String titulo, String mensaje, String tipo) {
        guardar(usuarioId, titulo, mensaje, tipo, null);
    }

    /** @param enlace sección del frontend a la que lleva (p. ej. "avisos?aviso=3"); el frontend antepone la ruta del rol */
    @Transactional
    public void guardar(Long usuarioId, String titulo, String mensaje, String tipo, String enlace) {
        usuarioApi.findById(usuarioId).ifPresent(usuario -> guardarVarios(List.of(usuario), titulo, mensaje, tipo, enlace));
    }

    /** Como guardar, pero no repite si el usuario tiene una igual sin leer (p. ej. "Horas por revisar"). */
    @Transactional
    public void guardarSiNoPendiente(Long usuarioId, String titulo, String mensaje, String tipo, String enlace) {
        if (!notificacionRepository.existsByUsuarioIdAndTituloAndEnlaceAndLeidaFalse(usuarioId, titulo, enlace)) {
            guardar(usuarioId, titulo, mensaje, tipo, enlace);
        }
    }

    /** Una notificación igual para varios usuarios (avisos masivos) en un solo guardado. */
    @Transactional
    public void guardarVarios(Collection<Usuario> usuarios, String titulo, String mensaje, String tipo, String enlace) {
        // La columna admite 255 caracteres
        String texto = mensaje.length() > 255 ? mensaje.substring(0, 252) + "..." : mensaje;
        notificacionRepository.saveAll(usuarios.stream().map(usuario -> Notificacion.builder()
                .usuario(usuario)
                .titulo(titulo.length() > 255 ? titulo.substring(0, 252) + "..." : titulo)
                .mensaje(texto)
                .tipo(tipo)
                .enlace(enlace)
                .leida(false)
                .build()).toList());
        // La campana se actualiza al instante en quien esté conectado
        eventos.publicar(usuarios.stream().map(Usuario::getId).toList(), EventosTiempoReal.NOTIFICACION,
                Map.of("titulo", titulo));
    }
}