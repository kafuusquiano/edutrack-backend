package com.edutrack.config;

import lombok.extern.slf4j.Slf4j;
import org.springframework.aop.interceptor.AsyncUncaughtExceptionHandler;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.scheduling.annotation.AsyncConfigurer;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;

import java.util.concurrent.Executor;

/**
 * Envío de correos en segundo plano: la petición responde sin esperar al servidor SMTP.
 * Solo EmailService es asíncrono: no toca la BD, así que no necesita la institución (TenantContext)
 * ni la sesión del usuario, que viven en el hilo de la petición.
 */
@Slf4j
@Configuration
@EnableAsync
public class AsyncConfig implements AsyncConfigurer {

    public static final String CORREO_EXECUTOR = "correoExecutor";

    @Bean(name = CORREO_EXECUTOR)
    public Executor correoExecutor() {
        ThreadPoolTaskExecutor executor = new ThreadPoolTaskExecutor();
        executor.setCorePoolSize(2);
        executor.setMaxPoolSize(4);
        executor.setQueueCapacity(200);
        executor.setThreadNamePrefix("correo-");
        executor.initialize();
        return executor;
    }

    // Un correo que falla no debe pasar desapercibido aunque nadie espere su resultado
    @Override
    public AsyncUncaughtExceptionHandler getAsyncUncaughtExceptionHandler() {
        return (ex, metodo, params) -> log.error("Fallo en tarea asíncrona {}: {}", metodo.getName(), ex.getMessage());
    }
}
