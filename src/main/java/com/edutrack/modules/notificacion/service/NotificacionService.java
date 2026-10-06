package com.edutrack.modules.notificacion.service;

import com.edutrack.common.service.EmailService;
import java.util.Map;
import java.util.List;
import java.util.Collection;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.modules.comunicacion.realtime.EventosTiempoReal;
import com.edutrack.modules.notificacion.entity.Notificacion;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.repository.UsuarioRepository;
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
    private final UsuarioRepository      usuarioRepository;
    private final EventosTiempoReal      eventos;

    public void notificarCambioEstado(Solicitud solicitud) {
        try {
            String email   = solicitud.getEstudiante().getEmail();
            String nombre  = solicitud.getEstudiante().getNombre();
            String estado  = solicitud.getEstado().name();
            String empresa = solicitud.getEmpresa().getNombre();

            emailService.enviarNotificacionSolicitud(email, nombre, estado, empresa);

            guardar(
                solicitud.getEstudiante().getId(),
                "Solicitud actualizada",
                "Tu solicitud en " + empresa + " cambió a estado: " + estado,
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

    public void notificarConvenioVencimiento(String email, String nombreEmpresa,
                                              String fechaVencimiento, Long usuarioId) {
        try {
            emailService.enviarAlertaConvenio(email, nombreEmpresa, fechaVencimiento);

            if (usuarioId != null) {
                guardar(usuarioId,
                    "⚠️ Convenio por vencer",
                    "El convenio con " + nombreEmpresa + " vence el " + fechaVencimiento,
                    "ALERTA");
            }
        } catch (Exception e) {
            log.warn("No se pudo enviar alerta de vencimiento: {}", e.getMessage());
        }
    }

    @Transactional
    public void guardar(Long usuarioId, String titulo, String mensaje, String tipo) {
        guardar(usuarioId, titulo, mensaje, tipo, null);
    }

    /** @param enlace sección del frontend a la que lleva (p. ej. "avisos?aviso=3"); el frontend antepone la ruta del rol */
    @Transactional
    public void guardar(Long usuarioId, String titulo, String mensaje, String tipo, String enlace) {
        usuarioRepository.findById(usuarioId).ifPresent(usuario -> guardarVarios(List.of(usuario), titulo, mensaje, tipo, enlace));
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