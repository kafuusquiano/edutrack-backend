package com.edutrack.shared.incidencias;

import com.edutrack.shared.tenant.TenantContext;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.authentication.AnonymousAuthenticationToken;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

import java.security.SecureRandom;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Punto único para informar una incidencia desde cualquier capa (manejador de errores, tareas programadas,
 * correos en segundo plano, almacenamiento de archivos, EduBot, login con Google).
 * Genera el código, toma la sesión e institución del hilo actual y publica {@link IncidenciaDetectada}.
 * Nunca lanza excepciones: informar una incidencia no puede empeorar el error que ya ocurrió.
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class Incidencias {

    public static final ZoneId ZONA_LIMA = ZoneId.of("America/Lima");
    private static final String ALFABETO = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789";  // sin 0/O ni 1/I
    private static final SecureRandom AZAR = new SecureRandom();
    // yyyyMMdd (BASIC_ISO_DATE añadiría la zona: INC-20261009-0500-...)
    private static final DateTimeFormatter FECHA_CODIGO = DateTimeFormatter.ofPattern("yyyyMMdd");

    /** Correos cuyo fallo se avisa a quien los originó (los demás solo quedan en el log) */
    private static final Set<String> CORREOS_IMPORTANTES = Set.of(
            "enviarInvitacion", "enviarCodigoEliminacion", "enviarAviso", "enviarSolicitudDocumento", "enviarAlertaConvenio");

    private final ApplicationEventPublisher eventos;

    /** Fallos seguidos por correo y destinatario (en memoria; se reinicia al entregar un correo a ese destinatario) */
    private final Map<String, Integer> fallosSeguidos = new ConcurrentHashMap<>();

    /** Código legible para soporte: INC-20261009-7F3K */
    public static String nuevoCodigo() {
        StringBuilder sb = new StringBuilder("INC-")
                .append(FECHA_CODIGO.format(Instant.now().atZone(ZONA_LIMA))).append('-');
        for (int i = 0; i < 4; i++) sb.append(ALFABETO.charAt(AZAR.nextInt(ALFABETO.length())));
        return sb.toString();
    }

    /** Informa una incidencia causada por una excepción. Devuelve su código. */
    public String registrar(TipoIncidencia tipo, String operacion, String clave, Throwable error, Map<String, String> datos) {
        return publicar(tipo, operacion, clave, describir(error), datos, 0);
    }

    /** Informa una incidencia sin excepción (p. ej. Gemini respondió con un error). Devuelve su código. */
    public String registrar(TipoIncidencia tipo, String operacion, String clave, String detalle, Map<String, String> datos) {
        return publicar(tipo, operacion, clave, recortar(detalle, 1000), datos, 0);
    }

    /** Un correo en segundo plano falló (lo llama el manejador de tareas asíncronas). */
    public void correoFallido(String metodo, Object[] params, Throwable error) {
        if (!CORREOS_IMPORTANTES.contains(metodo) || params == null || params.length == 0) return;
        String destinatario = String.valueOf(params[0]);
        int seguidos = fallosSeguidos.merge(metodo + "|" + destinatario, 1, Integer::sum);
        // Un aviso importante va a muchos destinatarios: se agrupa por autor, no por destinatario
        String clave = "CORREO|" + metodo + "|" + ("enviarAviso".equals(metodo) ? "*" : destinatario);
        Map<String, String> datos = new LinkedHashMap<>();
        datos.put("correo", metodo);
        datos.put("destinatario", destinatario);
        publicar(TipoIncidencia.CORREO_NO_ENTREGADO, "correo: " + metodo, clave, describir(error), datos, seguidos);
    }

    /** Un correo llegó al servidor de correo: se reinician los fallos seguidos de ese destinatario. */
    public void correoEntregado(String destinatario) {
        if (fallosSeguidos.isEmpty() || destinatario == null) return;
        fallosSeguidos.keySet().removeIf(k -> k.endsWith("|" + destinatario));
    }

    private String publicar(TipoIncidencia tipo, String operacion, String clave, String detalle,
                            Map<String, String> datos, int consecutivos) {
        String codigo = nuevoCodigo();
        try {
            eventos.publishEvent(new IncidenciaDetectada(codigo, tipo, Instant.now(), TenantContext.get(),
                    usuarioActual(), recortar(operacion, 200), recortar(clave, 255), detalle,
                    datos == null ? Map.of() : Map.copyOf(datos), consecutivos));
        } catch (Exception e) {
            log.error("No se pudo informar la incidencia {} ({}): {}", codigo, tipo, e.getMessage());
        }
        return codigo;
    }

    private static String usuarioActual() {
        Authentication a = SecurityContextHolder.getContext().getAuthentication();
        return a == null || !a.isAuthenticated() || a instanceof AnonymousAuthenticationToken ? null : a.getName();
    }

    /** Clase de la causa raíz, mensaje recortado y primera línea propia del stack (sin el stack completo) */
    public static String describir(Throwable error) {
        if (error == null) return null;
        Throwable raiz = error;
        while (raiz.getCause() != null && raiz.getCause() != raiz) raiz = raiz.getCause();
        StringBuilder sb = new StringBuilder(raiz.getClass().getSimpleName());
        if (raiz.getMessage() != null) sb.append(": ").append(recortar(raiz.getMessage(), 300));
        for (StackTraceElement e : error.getStackTrace()) {
            if (e.getClassName().startsWith("com.edutrack.")) {
                sb.append(" @ ").append(e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1))
                  .append('.').append(e.getMethodName()).append(':').append(e.getLineNumber());
                break;
            }
        }
        return recortar(sb.toString(), 1000);
    }

    /** Causa para agrupar: clase de la causa raíz + primer punto propio del stack */
    public static String causa(Throwable error) {
        if (error == null) return "-";
        Throwable raiz = error;
        while (raiz.getCause() != null && raiz.getCause() != raiz) raiz = raiz.getCause();
        String donde = "";
        for (StackTraceElement e : error.getStackTrace()) {
            if (e.getClassName().startsWith("com.edutrack.")) {
                donde = "@" + e.getClassName().substring(e.getClassName().lastIndexOf('.') + 1) + "." + e.getMethodName();
                break;
            }
        }
        return raiz.getClass().getSimpleName() + donde;
    }

    private static String recortar(String s, int max) {
        return s == null || s.length() <= max ? s : s.substring(0, max - 1) + "…";
    }
}
