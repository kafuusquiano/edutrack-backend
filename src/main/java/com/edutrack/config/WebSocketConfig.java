package com.edutrack.config;

import com.edutrack.modules.comunicacion.realtime.AutenticacionWebSocket;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.ChannelRegistration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.scheduling.concurrent.ThreadPoolTaskScheduler;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;
import org.springframework.web.socket.config.annotation.WebSocketTransportRegistration;

import java.util.Arrays;

/**
 * Tiempo real (chat, "escribiendo…", campana de notificaciones) con STOMP sobre WebSocket.
 * Broker en memoria: suficiente con una instancia del backend; con varias habría que usar un broker externo.
 */
@Configuration
@EnableWebSocketMessageBroker
@RequiredArgsConstructor
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    private final AutenticacionWebSocket autenticacion;

    @Value("${app.cors.origins}")
    private String origenes;

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws")
                .setAllowedOrigins(Arrays.stream(origenes.split(",")).map(String::trim)
                        .filter(o -> !o.isEmpty()).toArray(String[]::new));
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        ThreadPoolTaskScheduler latidos = new ThreadPoolTaskScheduler();
        latidos.setPoolSize(1);
        latidos.setThreadNamePrefix("ws-latido-");
        latidos.initialize();
        // Latido cada 20 s: los proxies (Railway) cortan conexiones inactivas
        registry.enableSimpleBroker("/queue").setHeartbeatValue(new long[]{20_000, 20_000}).setTaskScheduler(latidos);
        registry.setApplicationDestinationPrefixes("/app");
        registry.setUserDestinationPrefix("/user");
    }

    @Override
    public void configureClientInboundChannel(ChannelRegistration registration) {
        registration.interceptors(autenticacion);
    }

    @Override
    public void configureWebSocketTransport(WebSocketTransportRegistration registration) {
        // Los mensajes del cliente son pequeños ("escribiendo…"); los archivos van por la API
        registration.setMessageSizeLimit(16 * 1024);
    }
}
