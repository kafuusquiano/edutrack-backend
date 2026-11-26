package com.edutrack.modules.evaluacion.service;
// Recordatorio de evaluaciones pendientes a los 3 y a los 7 días de finalizada la práctica (estudiante y empresa)
import com.edutrack.modules.evaluacion.api.EvaluacionApi;
import com.edutrack.modules.evaluacion.entity.TipoEvaluacion;
import com.edutrack.modules.institucion.entity.Institucion;
import com.edutrack.modules.institucion.service.InstitucionService;
import com.edutrack.modules.notificacion.service.NotificacionService;
import com.edutrack.modules.solicitud.api.SolicitudApi;
import com.edutrack.modules.solicitud.entity.EstadoSolicitud;
import com.edutrack.modules.solicitud.entity.Solicitud;
import com.edutrack.modules.usuario.api.UsuarioApi;
import com.edutrack.modules.usuario.entity.Rol;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.shared.incidencias.Incidencias;
import com.edutrack.shared.incidencias.TipoIncidencia;
import com.edutrack.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
@Slf4j
public class RecordatoriosEvaluacion {

    /** Días desde el cierre en que se recuerda (una vez cada uno: la tarea corre una vez al día) */
    private static final Set<Long> DIAS = Set.of(3L, 7L);

    private final SolicitudApi        solicitudApi;
    private final EvaluacionApi       evaluacionApi;
    private final UsuarioApi          usuarioApi;
    private final InstitucionService  institucionService;
    private final NotificacionService notificacionService;
    private final Incidencias         incidencias;

    /** Todos los días a las 10:00. Cada institución por separado: las notificaciones deben quedar en la suya. */
    @Scheduled(cron = "0 0 10 * * *", zone = "America/Lima")
    public void recordar() {
        for (Institucion institucion : institucionService.getActivas()) {
            TenantContext.set(institucion.getId());
            try {
                recordarEnInstitucion(LocalDate.now());
            } catch (Exception e) {
                log.error("Recordatorios de evaluación: error en institución {}: {}", institucion.getCodigo(), e.getMessage());
                incidencias.registrar(TipoIncidencia.TAREA_PROGRAMADA_FALLIDA, "tarea: recordatorios de evaluación (" + institucion.getCodigo() + ")",
                        "TAREA|recordatorios de evaluación|" + Incidencias.causa(e), e, java.util.Map.of("institucion", institucion.getCodigo()));
            } finally {
                TenantContext.clear();
            }
        }
    }

    void recordarEnInstitucion(LocalDate hoy) {
        for (Solicitud s : solicitudApi.findByEstado(EstadoSolicitud.FINALIZADA)) {
            if (s.getFinalizadaEn() == null) continue;
            long dias = ChronoUnit.DAYS.between(s.getFinalizadaEn().toLocalDate(), hoy);
            if (!DIAS.contains(dias)) continue;

            if (evaluacionApi.findBySolicitudIdAndTipo(s.getId(), TipoEvaluacion.ESTUDIANTE_A_EMPRESA).isEmpty()) {
                notificacionService.recordarEvaluacion(s.getEstudiante(), s.getEmpresa().getNombre(), (int) dias);
            }
            if (evaluacionApi.findBySolicitudIdAndTipo(s.getId(), TipoEvaluacion.EMPRESA_A_ESTUDIANTE).isEmpty()) {
                for (Usuario u : evaluadoresEmpresa(s)) {
                    notificacionService.recordarEvaluacion(u, s.getEstudiante().getNombre(), (int) dias);
                }
            }
        }
    }

    /** Evalúa el supervisor asignado; si no hay, los administradores de la empresa */
    private List<Usuario> evaluadoresEmpresa(Solicitud s) {
        if (s.getSupervisor() != null && Boolean.TRUE.equals(s.getSupervisor().getActivo())) return List.of(s.getSupervisor());
        return usuarioApi.findByEmpresaIdAndRol(s.getEmpresa().getId(), Rol.EMPRESA).stream()
                .filter(u -> Boolean.TRUE.equals(u.getActivo())).toList();
    }
}
