package com.edutrack.security;

import com.edutrack.common.exception.BadRequestException;
import com.edutrack.modules.usuario.entity.CodigoVerificacion;
import com.edutrack.modules.usuario.repository.CodigoVerificacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.LocalDateTime;

/**
 * Valida los códigos enviados por correo (verificación, 2FA, recuperación, cambio de contraseña,
 * invitación). Un código admite como máximo {@value #MAX_INTENTOS} fallos: después se invalida,
 * lo que hace inviable adivinarlo por fuerza bruta.
 */
@Component
@RequiredArgsConstructor
public class VerificadorCodigos {

    public static final int MAX_INTENTOS = 5;

    private final CodigoVerificacionRepository codigoRepo;
    private final RegistroFallosCodigo         registroFallos;

    /**
     * Valida el último código vigente del email y lo marca como usado.
     * @param comoObtenerOtro texto de ayuda para pedir uno nuevo (p. ej. "Solicita uno nuevo.")
     */
    public void validarYConsumir(String email, String tipo, String ingresado, String comoObtenerOtro) {
        CodigoVerificacion cv = codigoRepo.findTopByEmailAndTipoAndUsadoFalseOrderByIdDesc(email, tipo)
                .orElseThrow(() -> new BadRequestException("Código inválido o expirado. " + comoObtenerOtro));

        if (LocalDateTime.now().isAfter(cv.getExpiraEn())) {
            throw new BadRequestException("El código expiró. " + comoObtenerOtro);
        }
        if (cv.getIntentos() >= MAX_INTENTOS) {
            throw new BadRequestException("Demasiados intentos con este código. " + comoObtenerOtro);
        }
        if (!iguales(cv.getCodigo(), ingresado)) {
            int restantes = registroFallos.registrar(cv.getId(), MAX_INTENTOS);
            throw new BadRequestException(restantes > 0
                    ? "Código incorrecto. Te quedan " + restantes + (restantes == 1 ? " intento." : " intentos.")
                    : "Código incorrecto. Agotaste los intentos: " + comoObtenerOtro.toLowerCase());
        }
        cv.setUsado(true);
        codigoRepo.save(cv);
    }

    // Comparación en tiempo constante: no revela por cuánto difiere el código
    private boolean iguales(String esperado, String ingresado) {
        if (ingresado == null) return false;
        return MessageDigest.isEqual(esperado.getBytes(StandardCharsets.UTF_8),
                ingresado.trim().getBytes(StandardCharsets.UTF_8));
    }
}
