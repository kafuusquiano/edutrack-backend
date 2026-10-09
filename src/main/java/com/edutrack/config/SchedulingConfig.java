package com.edutrack.config;

import com.edutrack.shared.incidencias.Incidencias;
import com.edutrack.shared.incidencias.TipoIncidencia;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.SchedulingConfigurer;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.scheduling.config.ScheduledTaskRegistrar;

import java.util.Map;

/**
 * Tareas programadas (@Scheduled): un hilo, como antes, pero un error que escapa de una tarea queda registrado
 * como incidencia (aviso al dueño de la plataforma) además de en el log. Las tareas que procesan institución por
 * institución capturan sus errores ellas mismas e informan la incidencia con la institución afectada.
 */
@Slf4j
@Configuration
@RequiredArgsConstructor
public class SchedulingConfig implements SchedulingConfigurer {

    private final ObjectProvider<Incidencias> incidencias;

    @Override
    public void configureTasks(ScheduledTaskRegistrar registrar) {
        ThreadPoolTaskScheduler planificador = new ThreadPoolTaskScheduler();
        planificador.setPoolSize(1);
        planificador.setThreadNamePrefix("tareas-");
        planificador.setErrorHandler(error -> {
            log.error("Tarea programada falló: {}", error.getMessage(), error);
            incidencias.ifAvailable(i -> i.registrar(TipoIncidencia.TAREA_PROGRAMADA_FALLIDA, "tarea programada",
                    "TAREA|" + Incidencias.causa(error), error, Map.of()));
        });
        planificador.initialize();
        registrar.setTaskScheduler(planificador);
    }
}
