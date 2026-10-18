package com.edutrack.config;

import com.edutrack.shared.incidencias.Incidencias;
import com.edutrack.shared.tenant.TenantContext;
import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.task.TaskDecorator;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.security.core.context.SecurityContext;
import org.springframework.security.core.context.SecurityContextHolder;

import java.util.concurrent.Executor;

/**
 * Trabajo en segundo plano:
 * <ul>
 *   <li><b>correo-</b>: envío de correos (EmailService); la petición responde sin esperar al servidor SMTP, y
 *       si la petición tiene transacción el correo sale solo cuando se confirma.</li>
 *   <li><b>incidencias-</b>: registro y aviso de incidencias (un solo hilo: avisos en orden y sin duplicados).</li>
 * </ul>
 * Las tareas reciben la sesión y la institución del hilo que las lanzó: si un correo falla, la incidencia sabe
 * quién lo originó para avisarle en la campana.
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    public static final String CORREO_EXECUTOR = "correoExecutor";
    public static final String INCIDENCIAS_EXECUTOR = "incidenciasExecutor";

    // Perezoso: Incidencias se crea después de esta configuración
    private final ObjectProvider<Incidencias> incidencias;

    public AsyncConfig(ObjectProvider<Incidencias> incidencias) {
        this.incidencias = incidencias;
    }

    @Bean(name = CORREO_EXECUTOR)
    public Executor correoExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("correo-");
        executor.setTaskDecorator(conContexto());
        executor.initialize();
        // Dentro de una transacción, el correo sale solo si se confirma (ver EjecutorTrasCommit)
        return new EjecutorTrasCommit(executor);
    }

    @Bean(name = INCIDENCIAS_EXECUTOR)
    public Executor incidenciasExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(1);
        executor.setMaxPoolSize(1);
        executor.setQueueCapacity(500);
        executor.setThreadNamePrefix("incidencias-");
        executor.initialize();
        return executor;
    }

    /** Copia la sesión (SecurityContext) y la institución (TenantContext) al hilo de la tarea */
    private static TaskDecorator conContexto() {
        return tarea -> {
            SecurityContext sesion = SecurityContextHolder.getContext();
            Long institucion = TenantContext.get();
            return () -> {
                SecurityContextHolder.setContext(sesion);
                if (institucion != null) TenantContext.set(institucion);
                try {
                    tarea.run();
                } finally {
                    SecurityContextHolder.clearContext();
                    TenantContext.clear();
                }
            };
        };
    }

    // Un correo que falla no debe pasar desapercibido aunque nadie espere su resultado
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, metodo, params) -> {
            log.error("Fallo en tarea asíncrona {}: {}", metodo.getName(), ex.getMessage());
            // Correos importantes (invitación, aviso, documento pedido...): incidencia con aviso en la campana
            if (metodo.getDeclaringClass().getSimpleName().equals("EmailService")) {
                incidencias.ifAvailable(i -> i.correoFallido(metodo.getName(), params, ex));
            }
        };
    }
}
