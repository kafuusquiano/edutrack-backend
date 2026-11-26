package com.edutrack.modules.seguimiento.service;

import com.edutrack.shared.incidencias.TipoIncidencia;
import com.edutrack.shared.incidencias.Incidencias;// Recordatorio semanal a quien tiene horas o informes por revisar desde hace días
import com.edutrack.shared.tenant.TenantContext;
import com.edutrack.modules.horas.entity.EstadoHoras;
import com.edutrack.modules.horas.entity.RegistroHoras;
import com.edutrack.modules.horas.api.RegistroHorasApi;
import com.edutrack.modules.horas.service.RegistroHorasService;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.entity.Usuario;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecordatoriosSeguimiento {

    private static final int DIAS_SIN_REVISAR = 3;

    private final RegistroHorasApi horasApi;
    private final RegistroHorasService    horasService;
    private final InstitucionService      institucionService;
    private final NotificacionService     notificacionService;
    private final Incidencias incidencias;

    /** Lunes a las 9:00. Cada institución por separado: las notificaciones deben quedar en la suya. */
    @Scheduled(cron = "0 0 9 * * MON", zone = "America/Lima")
    public void recordarRevisiones() {
        for (Institucion institucion : institucionService.getActivas()) {
            TenantContext.set(institucion.getId());
            try {
                recordarHoras();
            } catch (Exception e) {
                log.error("Recordatorios: error en institución {}: {}", institucion.getCodigo(), e.getMessage());
                incidencias.registrar(TipoIncidencia.TAREA_PROGRAMADA_FALLIDA, "tarea: recordatorios de seguimiento (" + institucion.getCodigo() + ")",
                        "TAREA|recordatorios de seguimiento|" + Incidencias.causa(e), e, java.util.Map.of("institucion", institucion.getCodigo()));
            } finally {
                TenantContext.clear();
            }
        }
    }

    private void recordarHoras() {
        List<RegistroHoras> atrasadas = horasApi.findByEstadoAndCreadoEnBefore(
                EstadoHoras.PENDIENTE, LocalDateTime.now().minusDays(DIAS_SIN_REVISAR));
        Map<Solicitud, Integer> porPractica = atrasadas.stream().collect(Collectors.groupingBy(
                RegistroHoras::getSolicitud, LinkedHashMap::new, Collectors.summingInt(RegistroHoras::getHoras)));
        porPractica.forEach((s, horas) -> {
            for (Usuario revisor : horasService.revisoresDe(s)) {
                notificacionService.guardarSiNoPendiente(revisor.getId(), "Horas por revisar",
                        s.getEstudiante().getNombre() + " tiene " + horas + " horas esperando tu aprobación desde hace más de "
                                + DIAS_SIN_REVISAR + " días", "ALERTA", "horas?solicitud=" + s.getId());
            }
        });
        if (!porPractica.isEmpty()) log.info("Recordatorio de horas: {} prácticas con horas atrasadas", porPractica.size());
    }
}
