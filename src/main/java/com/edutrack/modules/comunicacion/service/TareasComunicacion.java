package com.edutrack.modules.comunicacion.service;
// Tareas programadas de comunicación: resumen por correo de mensajes sin leer y retención de datos
import com.edutrack.common.service.EmailService;
import com.edutrack.modules.comunicacion.entity.CanalConversacion;
import com.edutrack.modules.comunicacion.entity.Conversacion;
import com.edutrack.modules.comunicacion.entity.ConversacionLectura;
import com.edutrack.modules.comunicacion.repository.AdjuntoRepository;
import com.edutrack.modules.comunicacion.repository.AvisoRepository;
import com.edutrack.modules.comunicacion.repository.ConversacionLecturaRepository;
import com.edutrack.modules.comunicacion.repository.ConversacionRepository;
import com.edutrack.modules.comunicacion.repository.MensajeRepository;
import com.edutrack.modules.notificacion.repository.NotificacionRepository;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.entity.Usuario;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;

/**
 * Sin petición no hay institución en contexto: estas tareas ven los datos de todas las instituciones.
 */
@Component
@RequiredArgsConstructor
@Slf4j
public class TareasComunicacion {

    /** Un mensaje sin leer durante este tiempo genera un correo de resumen. */
    private static final int MINUTOS_SIN_LEER = 30;
    /** Conversaciones de prácticas cerradas y avisos se conservan 1 año (política de privacidad). */
    private static final int DIAS_RETENCION = 365;
    private static final int DIAS_NOTIFICACIONES_LEIDAS = 180;

    private final ConversacionLecturaRepository lecturaRepository;
    private final ConversacionRepository        conversacionRepository;
    private final MensajeRepository             mensajeRepository;
    private final AdjuntoRepository             adjuntoRepository;
    private final AdjuntoService                adjuntoService;
    private final AvisoRepository               avisoRepository;
    private final AvisoService                  avisoService;
    private final NotificacionRepository        notificacionRepository;
    private final EmailService                  emailService;
    private final ReglasConversacion            reglas;

    /**
     * Cada 10 minutos: un solo correo por conversación con los mensajes que llevan más de 30 minutos
     * sin leer. No se repite por los mismos mensajes (correoHastaId).
     */
    @Scheduled(fixedDelay = 10 * 60 * 1000, initialDelay = 2 * 60 * 1000)
    @Transactional
    public void resumenMensajesSinLeer() {
        LocalDateTime hasta = LocalDateTime.now().minusMinutes(MINUTOS_SIN_LEER);
        int enviados = 0;
        for (ConversacionLectura l : lecturaRepository.findAll()) {
            Usuario u = l.getUsuario();
            Solicitud s = l.getConversacion().getSolicitud();
            // Quien ya no participa (supervisor reasignado, cuenta desactivada) no recibe nada
            if (!Boolean.TRUE.equals(u.getActivo()) || !reglas.participa(u, s, l.getConversacion().getCanal())) continue;

            long desde = Math.max(l.getUltimoLeidoId(), l.getCorreoHastaId());
            Object[] pendientes = mensajeRepository.pendientesDeCorreo(l.getConversacion().getId(), u.getId(), desde, hasta).get(0);
            long cantidad = (Long) pendientes[0];
            if (cantidad == 0) continue;

            l.setCorreoHastaId((Long) pendientes[1]);
            lecturaRepository.save(l);
            try {
                emailService.enviarMensajesSinLeer(u.getEmail(), u.getNombre(), (int) cantidad,
                        conQuien(u, s, l.getConversacion().getCanal()));
                enviados++;
            } catch (Exception e) {
                log.warn("No se pudo encolar el resumen de mensajes: {}", e.getMessage());
            }
        }
        if (enviados > 0) log.info("Resúmenes de mensajes sin leer enviados: {}", enviados);
    }

    /** Todos los días a las 04:15: se borra lo que superó el plazo de conservación, archivos incluidos. */
    @Scheduled(cron = "0 15 4 * * *")
    @Transactional
    public void aplicarRetencion() {
        LocalDateTime limite = LocalDateTime.now().minusDays(DIAS_RETENCION);

        int conversaciones = 0;
        for (Conversacion c : conversacionRepository.findByUltimoMensajeEnBefore(limite)) {
            // Solo prácticas cerradas: una práctica larga en curso conserva su historial
            if (!reglas.soloLectura(c.getSolicitud())) continue;
            adjuntoService.eliminar(adjuntoRepository.findByMensajeConversacionId(c.getId()));
            conversacionRepository.delete(c);   // mensajes y lecturas se borran en cascada (V9)
            conversaciones++;
        }

        int avisos = 0;
        for (var aviso : avisoRepository.findByCreadoEnBefore(limite)) {
            avisoService.eliminarPorRetencion(aviso);
            avisos++;
        }

        notificacionRepository.deleteByLeidaTrueAndCreadoEnBefore(LocalDateTime.now().minusDays(DIAS_NOTIFICACIONES_LEIDAS));
        if (conversaciones + avisos > 0) {
            log.info("Retención: {} conversaciones y {} avisos eliminados", conversaciones, avisos);
        }
    }

    private String conQuien(Usuario u, Solicitud s, CanalConversacion canal) {
        if (reglas.esEstudianteDe(u, s)) {
            return canal == CanalConversacion.COORDINACION ? "Coordinación de prácticas" : s.getEmpresa().getNombre();
        }
        return s.getEstudiante().getNombre();
    }
}
