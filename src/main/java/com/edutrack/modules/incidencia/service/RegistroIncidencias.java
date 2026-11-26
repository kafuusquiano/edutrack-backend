package com.edutrack.modules.incidencia.service;

import com.edutrack.config.AsyncConfig;
import com.edutrack.modules.incidencia.entity.EstadoAviso;
import com.edutrack.modules.incidencia.entity.Incidencia;
import com.edutrack.modules.incidencia.repository.IncidenciaRepository;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.api.SolicitudApi;
import com.edutrack.modules.usuario.api.UsuarioApi;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.shared.incidencias.IncidenciaDetectada;
import com.edutrack.shared.incidencias.TipoIncidencia;
import com.edutrack.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Async;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Procesa cada incidencia en segundo plano (hilo "incidencias-"): la registra, la agrupa con las repetidas
 * dentro de su ventana y decide el aviso. La petición del usuario ya respondió: nada de esto la retrasa.
 * Es synchronized para que dos repeticiones simultáneas no envíen dos avisos.
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class RegistroIncidencias {

    private final IncidenciaRepository repositorio;
    private final UsuarioApi usuarioApi;
    private final InstitucionService institucionService;
    private final NotificacionService notificacionService;
    private final SolicitudApi solicitudApi;
    private final CorreoIncidencias correo;
    private final ObjectMapper objectMapper;

    /** INCIDENCIAS_ADMIN_EMAIL; si no está definido, la cuenta de plataforma (PLATAFORMA_ADMIN_EMAIL) */
    @Value("${app.incidencias.admin-email:}")
    private String adminEmail;

    @Async(AsyncConfig.INCIDENCIAS_EXECUTOR)
    @EventListener
    public synchronized void procesar(IncidenciaDetectada ev) {
        if (ev.institucionId() != null) TenantContext.set(ev.institucionId());
        try {
            procesarEnContexto(ev);
        } catch (Exception e) {
            log.error("No se pudo registrar la incidencia {} ({}): {}", ev.codigo(), ev.tipo(), e.getMessage(), e);
        } finally {
            TenantContext.clear();
        }
    }

    private void procesarEnContexto(IncidenciaDetectada ev) {
        TipoIncidencia tipo = ev.tipo();
        Usuario usuario = ev.usuarioEmail() == null ? null : usuarioApi.findByEmail(ev.usuarioEmail()).orElse(null);
        // Las de usuario se agrupan por usuario + causa; las operativas, solo por causa
        String clave = tipo.operativa || usuario == null ? ev.clave() : "U" + usuario.getId() + "|" + ev.clave();
        LocalDateTime ahora = LocalDateTime.ofInstant(ev.ocurridoEn(), ZoneId.systemDefault());
        LocalDateTime desde = ahora.minusMinutes(tipo.ventanaMinutos);

        Incidencia inc = Incidencia.builder()
                .codigo(ev.codigo()).tipo(tipo)
                .severidad(ev.consecutivos() >= 3 ? "CRITICA" : "NORMAL")
                .institucionId(ev.institucionId()).usuarioId(usuario != null ? usuario.getId() : null)
                .operacion(ev.operacion()).clave(clave).detalle(ev.detalle())
                .ocurridoEn(ahora).ocurrencias(1).correoEstado(EstadoAviso.NO_APLICA)
                .build();

        long vecesEnVentana = repositorio.countByClaveAndOcurridoEnAfter(clave, desde) + 1;
        EstadoAviso yaAvisado = tipo == TipoIncidencia.CORREO_NO_ENTREGADO ? EstadoAviso.CAMPANA : EstadoAviso.ENVIADO;
        var previa = repositorio.findFirstByClaveAndCorreoEstadoAndOcurridoEnAfterOrderByOcurridoEnAsc(clave, yaAvisado, desde);

        if (previa.isPresent()) {
            // Misma causa ya avisada en la ventana: se agrupa (no se bombardea al destinatario)
            Incidencia primera = previa.get();
            primera.setOcurrencias(primera.getOcurrencias() + 1);
            repositorio.save(primera);
            inc.setAgrupadaEn(primera.getCodigo());
            inc.setCorreoEstado(EstadoAviso.SUPRIMIDO);
        } else if (tipo == TipoIncidencia.CORREO_NO_ENTREGADO) {
            try {
                avisarEnCampana(inc, usuario, ev);
            } catch (Exception e) {
                // El aviso falló, pero la incidencia no se pierde: queda registrada como FALLIDO
                log.error("No se pudo avisar en la campana la incidencia {}: {}", ev.codigo(), e.getMessage());
                inc.setCorreoEstado(EstadoAviso.FALLIDO);
            }
        } else if (tipo.operativa) {
            if (vecesEnVentana < tipo.umbral) {
                inc.setCorreoEstado(EstadoAviso.BAJO_UMBRAL);
            } else if (adminEmail == null || adminEmail.isBlank()) {
                log.warn("Incidencia {} sin destinatario: define INCIDENCIAS_ADMIN_EMAIL o PLATAFORMA_ADMIN_EMAIL", ev.codigo());
            } else {
                inc.setOcurrencias((int) vecesEnVentana);
                anotarEnvio(inc, correo.operativa(adminEmail, inc, nombreInstitucion(ev.institucionId()), vecesEnVentana));
            }
        } else if (usuario != null) {
            String practicante = tipo == TipoIncidencia.CONSTANCIA_NO_EMITIDA ? practicante(ev.operacion()) : null;
            anotarEnvio(inc, correo.alUsuario(usuario.getEmail(), usuario.getNombre(), inc,
                    OperacionesUsuario.describir(ev.operacion()), OperacionesUsuario.esConsulta(ev.operacion()), practicante));
        }

        repositorio.save(inc);
        registrarEnLog(inc, ev, vecesEnVentana);
    }

    /** Correo no entregado: se avisa en la campana a quien lo originó (otro correo también fallaría) */
    private void avisarEnCampana(Incidencia inc, Usuario originador, IncidenciaDetectada ev) {
        if (originador == null) return;  // p. ej. alertas de convenio de la tarea diaria: solo registro
        String destinatario = ev.datos().getOrDefault("destinatario", "");
        String mensaje = switch (ev.datos().getOrDefault("correo", "")) {
            case "enviarInvitacion" -> "No pudimos enviar la invitación a " + destinatario
                    + ". Revisa que el correo esté bien escrito y reenvíala.";
            case "enviarCodigoEliminacion" -> "No pudimos enviarte el código para eliminar tu cuenta. Inténtalo de nuevo en unos minutos.";
            case "enviarAviso" -> "No pudimos enviar por correo tu aviso importante a uno o más destinatarios. Lo verán igualmente en EduTrack.";
            case "enviarSolicitudDocumento" -> "No pudimos avisar por correo a " + destinatario
                    + " de tu pedido de documento. Lo verá igualmente en el chat.";
            default -> "No pudimos enviar un correo a " + destinatario + ".";
        };
        if ("CRITICA".equals(inc.getSeveridad())) mensaje += " (falló " + ev.consecutivos() + " veces seguidas)";
        // La notificación pertenece a la institución de quien la recibe; la cuenta de plataforma no tiene institución
        // en su sesión, pero sí una propia (interna): sin esto la notificación no se podía guardar
        TenantContext.set(originador.getInstitucionId());
        notificacionService.guardar(originador.getId(), "No se pudo enviar un correo", mensaje + " Código: " + inc.getCodigo(), "ALERTA");
        inc.setCorreoEstado(EstadoAviso.CAMPANA);
    }

    private void anotarEnvio(Incidencia inc, boolean enviado) {
        inc.setCorreoEstado(enviado ? EstadoAviso.ENVIADO : EstadoAviso.FALLIDO);
        if (enviado) inc.setCorreoEnviadoEn(LocalDateTime.now());
    }

    private String practicante(String operacion) {
        Long id = OperacionesUsuario.solicitudId(operacion);
        try {
            return id == null ? null : solicitudApi.findById(id).map(s -> s.getEstudiante().getNombre()).orElse(null);
        } catch (Exception e) {
            return null;
        }
    }

    private String nombreInstitucion(Long id) {
        try {
            return id == null ? null : institucionService.getById(id).getNombre();
        } catch (Exception e) {
            return null;
        }
    }

    /** Una línea JSON por incidencia; las críticas (correo que falla 3 veces seguidas) con nivel ERROR */
    private void registrarEnLog(Incidencia inc, IncidenciaDetectada ev, long vecesEnVentana) {
        Map<String, Object> l = new LinkedHashMap<>();
        l.put("codigo", inc.getCodigo());
        l.put("tipo", inc.getTipo());
        l.put("severidad", inc.getSeveridad());
        l.put("ocurridoEn", inc.getOcurridoEn().toString());
        l.put("usuarioId", inc.getUsuarioId());
        l.put("institucionId", inc.getInstitucionId());
        l.put("operacion", inc.getOperacion());
        l.put("vecesEnVentana", vecesEnVentana);
        l.put("aviso", inc.getCorreoEstado());
        l.put("agrupadaEn", inc.getAgrupadaEn());
        l.put("detalle", inc.getDetalle());
        String json;
        try {
            json = objectMapper.writeValueAsString(l);
        } catch (Exception e) {
            json = l.toString();
        }
        if ("CRITICA".equals(inc.getSeveridad())) log.error("INCIDENCIA CRÍTICA {}", json);
        else log.warn("INCIDENCIA {}", json);
    }

    /** Conservación: 6 meses */
    @Scheduled(cron = "0 45 4 * * *", zone = "America/Lima")
    @Transactional
    public void borrarAntiguas() {
        int n = repositorio.borrarAnteriores(LocalDateTime.now().minusMonths(6));
        if (n > 0) log.info("Incidencias de más de 6 meses eliminadas: {}", n);
    }
}
