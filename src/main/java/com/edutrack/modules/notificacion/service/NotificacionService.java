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
                "¡Horas completadas! 🎉",
                "Has completado las horas mínimas requeridas. ¡Felicitaciones!",
                "EXITO");
        } catch (Exception e) {
            log.warn("No se pudo notificar horas completas: {}", e.getMessage());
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
                    vencido ? "⚠️ Convenio vencido" : "⚠️ Convenio por vencer",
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