package com.edutrack.modules.calendario.service;

import com.edutrack.shared.incidencias.TipoIncidencia;
import com.edutrack.shared.incidencias.Incidencias;// Recordatorios diarios: tareas por vencer, prácticas por terminar y cierre de ofertas vencidas
import com.edutrack.shared.tenant.TenantContext;
import com.edutrack.modules.comunicacion.api.AvisoDestinatarioApi;
import com.edutrack.modules.horas.api.RegistroHorasApi;
import com.edutrack.modules.horas.service.RegistroHorasService;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.oferta.entity.OfertaPractica;
import com.edutrack.modules.oferta.api.OfertaPracticaApi;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.solicitud.api.SolicitudApi;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.api.UsuarioApi;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.util.List;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecordatoriosDiarios {

    private static final int DIAS_AVISO_TAREA = 2;
    private static final int DIAS_FIN_PRACTICA = 7;

    private final AvisoDestinatarioApi destinatarioApi;
    private final SolicitudApi         solicitudApi;
    private final RegistroHorasApi     horasApi;
    private final RegistroHorasService        horasService;
    private final OfertaPracticaApi    ofertaApi;
    private final UsuarioApi           usuarioApi;
    private final InstitucionService          institucionService;
    private final NotificacionService         notificacionService;
    private final Incidencias incidencias;

    /** Todos los días a las 8:00, institución por institución (las notificaciones quedan en la suya). */
    @Scheduled(cron = "0 0 8 * * *", zone = "America/Lima")
    public void ejecutar() {
        for (Institucion institucion : institucionService.getActivas()) {
            TenantContext.set(institucion.getId());
            try {
                recordar(institucion);
            } catch (Exception e) {
                log.error("Recordatorios diarios: error en {}: {}", institucion.getCodigo(), e.getMessage());
                incidencias.registrar(TipoIncidencia.TAREA_PROGRAMADA_FALLIDA, "tarea: recordatorios diarios (" + institucion.getCodigo() + ")",
                        "TAREA|recordatorios diarios|" + Incidencias.causa(e), e, java.util.Map.of("institucion", institucion.getCodigo()));
            } finally {
                TenantContext.clear();
            }
        }
    }

    void recordar(Institucion institucion) {
        LocalDate hoy = LocalDate.now();

        // Tareas de avisos que vencen en 2 días y siguen sin hacerse
        destinatarioApi.findByAvisoFechaLimiteAndCompletadoEnIsNullAndAvisoRequiereAccionTrue(hoy.plusDays(DIAS_AVISO_TAREA))
                .forEach(d -> notificacionService.guardarSiNoPendiente(d.getUsuario().getId(), "Tarea por vencer",
                        "«" + d.getAviso().getTitulo() + "» vence el " + d.getAviso().getFechaLimite(), "ALERTA",
                        "avisos?aviso=" + d.getAviso().getId()));

        // Prácticas que terminan en una semana
        for (Solicitud s : solicitudApi.findByEstadoAndFechaFin(EstadoSolicitud.EN_CURSO, hoy.plusDays(DIAS_FIN_PRACTICA))) {
            int aprobadas = horasApi.sumHorasAprobadas(s.getId());
            int requeridas = institucion.getHorasRequeridas();
            String enlace = "practicas?solicitud=" + s.getId();
            notificacionService.guardar(s.getEstudiante().getId(), "Tu práctica termina en una semana",
                    "Llevas " + aprobadas + " de " + requeridas + " horas aprobadas. Registra lo pendiente y entrega tu informe final.",
                    "ALERTA", enlace);
            horasService.revisoresDe(s).forEach(r -> notificacionService.guardar(r.getId(), "Práctica por terminar",
                    "La práctica de " + s.getEstudiante().getNombre() + " termina el " + s.getFechaFin()
                            + ". Revisa sus horas pendientes y finalízala cuando corresponda.", "INFO", enlace));
            if (aprobadas < requeridas) {
                usuarioApi.findByInstitucionIdAndRolInAndActivoTrue(institucion.getId(), List.of(Rol.COORDINADOR, Rol.ADMIN_INSTITUCION))
                        .forEach(c -> notificacionService.guardar(c.getId(), "Práctica por terminar sin horas completas",
                                s.getEstudiante().getNombre() + " termina el " + s.getFechaFin() + " con " + aprobadas + " de "
                                        + requeridas + " horas aprobadas", "ALERTA", enlace));
            }
        }

        // Ofertas cuyo plazo de postulación ya pasó
        List<OfertaPractica> vencidas = ofertaApi.findByEstadoAndCierrePostulacionBetween(
                OfertaPractica.Estado.ABIERTA, LocalDate.of(2000, 1, 1), hoy.minusDays(1));
        vencidas.forEach(o -> o.setEstado(OfertaPractica.Estado.CERRADA));
        ofertaApi.saveAll(vencidas);
    }
}
