package com.edutrack.security.websocket;

import com.edutrack.shared.realtime.DifusorWebSocket;
import com.edutrack.shared.tenant.TenantContext;
import com.edutrack.modules.usuario.entity.Usuario;
import com.edutrack.security.jwt.AutenticadorJwt;
import lombok.RequiredArgsConstructor;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.MessageDeliveryException;
import org.springframework.messaging.MessageHandler;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.ExecutorChannelInterceptor;
import org.springframework.messaging.support.MessageHeaderAccessor;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.stereotype.Component;

import java.security.Principal;

/**
 * Seguridad del WebSocket:
 *  · CONNECT: exige el mismo JWT que la API (cabecera Authorization del frame STOMP).
 *  · SUBSCRIBE: solo a la cola privada propia (/user/queue/eventos).
 *  · SEND: solo a destinos de la aplicación (/app/...), con la institución y el usuario en contexto.
 */
@Component
@RequiredArgsConstructor
public class AutenticacionWebSocket implements ExecutorChannelInterceptor {

    /** Usuario de la sesión WebSocket: su nombre es el id (las colas privadas no exponen el email). */
    public record UsuarioConectado(Usuario usuario) implements Principal {
        @Override
        public String getName() {
            return usuario.getId().toString();
        }
    }

    private final AutenticadorJwt autenticador;

    @Override
    public Message<?> preSend(Message<?> message, MessageChannel channel) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor == null || accessor.getCommand() == null) return message;

        switch (accessor.getCommand()) {
            case CONNECT -> accessor.setUser(conectar(accessor.getFirstNativeHeader("Authorization")));
            case SUBSCRIBE -> {
                if (!(accessor.getUser() instanceof UsuarioConectado)
                        || !DifusorWebSocket.COLA_USUARIO.equals(accessor.getDestination())) {
                    throw new MessageDeliveryException("Suscripción no permitida");
                }
            }
            case SEND -> {
                String destino = accessor.getDestination();
                if (!(accessor.getUser() instanceof UsuarioConectado) || destino == null || !destino.startsWith("/app/")) {
                    throw new MessageDeliveryException("Destino no permitido");
                }
            }
            default -> { }
        }
        return message;
    }

    private UsuarioConectado conectar(String cabecera) {
        try {
            UserDetails usuario = cabecera != null && cabecera.startsWith("Bearer ")
                    ? autenticador.autenticar(cabecera.substring(7)) : null;
            if (!(usuario instanceof Usuario u)) throw new MessageDeliveryException("Sesión inválida o expirada");
            return new UsuarioConectado(u);
        } finally {
            TenantContext.clear();
        }
    }

    // Los mensajes a /app/... se procesan en otro hilo: ahí se pone la institución y el usuario
    @Override
    public Message<?> beforeHandle(Message<?> message, MessageChannel channel, MessageHandler handler) {
        StompHeaderAccessor accessor = MessageHeaderAccessor.getAccessor(message, StompHeaderAccessor.class);
        if (accessor != null && StompCommand.SEND.equals(accessor.getCommand())
                && accessor.getUser() instanceof UsuarioConectado conectado) {
            Usuario u = conectado.usuario();
            TenantContext.set(u.getInstitucionId());
            SecurityContextHolder.getContext().setAuthentication(
                    new UsernamePasswordAuthenticationToken(u, null, u.getAuthorities()));
        }
        return message;
    }

    @Override
    public void afterMessageHandled(Message<?> message, MessageChannel channel, MessageHandler handler, Exception ex) {
        TenantContext.clear();
        SecurityContextHolder.clearContext();
    }
}
