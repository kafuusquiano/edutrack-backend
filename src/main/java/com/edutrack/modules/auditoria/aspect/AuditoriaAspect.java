package com.edutrack.modules.auditoria.aspect;
// AOP: intercepta operaciones críticas y guarda log de auditoría
import com.edutrack.modules.auditoria.entity.LogAuditoria;
import com.edutrack.modules.auditoria.repository.LogAuditoriaRepository;
import jakarta.servlet.http.HttpServletRequest;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.aspectj.lang.JoinPoint;
import org.aspectj.lang.annotation.AfterReturning;
import org.aspectj.lang.annotation.Aspect;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

import java.util.Arrays;
import java.util.stream.Collectors;

@Aspect
@Component
@RequiredArgsConstructor
@Slf4j
public class AuditoriaAspect {

    private final LogAuditoriaRepository logRepository;

    @AfterReturning("execution(* com.edutrack.modules.*.controller.*Controller.create(..)) || " +
                    "execution(* com.edutrack.modules.*.controller.*Controller.update*(..)) || " +
                    "execution(* com.edutrack.modules.*.controller.*Controller.delete(..)) || " +
                    "execution(* com.edutrack.modules.*.controller.*Controller.registrar(..)) || " +
                    "execution(* com.edutrack.modules.*.controller.*Controller.invitar*(..)) || " +
                    "execution(* com.edutrack.modules.*.controller.*Controller.toggle*(..)) || " +
                    "execution(* com.edutrack.modules.*.controller.*Controller.asignar*(..)) || " +
                    // Acceso a archivos con datos personales (documentos, CV): queda quién lo abrió
                    "execution(* com.edutrack.modules.*.controller.*Controller.descargar*(..))")
    public void logAccion(JoinPoint jp) {
        try {
            Authentication auth = SecurityContextHolder.getContext().getAuthentication();
            String usuario = auth != null ? auth.getName() : "anonimo";
            String accion  = jp.getSignature().getName();
            String entidad = jp.getTarget().getClass().getSimpleName();
            String ip      = getClientIp();

            LogAuditoria log = LogAuditoria.builder()
                    .usuario(usuario)
                    .accion(accion)
                    .entidad(entidad)
                    .detalle(entidad + "." + accion + " ejecutado" + idsAfectados(jp))
                    .ip(ip)
                    .build();

            logRepository.save(log);
        } catch (Exception e) {
            log.warn("No se pudo registrar auditoría: {}", e.getMessage());
        }
    }

    // IDs de recursos recibidos como argumento (ej. la cuenta desactivada o la solicitud modificada)
    private String idsAfectados(JoinPoint jp) {
        String ids = Arrays.stream(jp.getArgs())
                .filter(a -> a instanceof Long)
                .map(String::valueOf)
                .collect(Collectors.joining(", "));
        return ids.isEmpty() ? "" : " (id: " + ids + ")";
    }

    private String getClientIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) return "unknown";
            HttpServletRequest request = attrs.getRequest();
            String ip = request.getHeader("X-Forwarded-For");
            return (ip != null && !ip.isEmpty()) ? ip.split(",")[0] : request.getRemoteAddr();
        } catch (Exception e) {
            return "unknown";
        }
    }
}