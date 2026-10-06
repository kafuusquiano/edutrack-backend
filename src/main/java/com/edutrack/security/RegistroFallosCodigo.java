package com.edutrack.security;

import com.edutrack.modules.usuario.repository.CodigoVerificacionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * Suma un fallo a un código en una transacción PROPIA: quien valida el código lanza un error
 * a continuación y deshace su transacción; sin esto, el contador volvería a cero en cada intento.
 */
@Component
@RequiredArgsConstructor
public class RegistroFallosCodigo {

    private final CodigoVerificacionRepository codigoRepo;

    /** Devuelve los intentos que quedan; al agotarse, el código queda invalidado. */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public int registrar(Long codigoId, int maximo) {
        return codigoRepo.findById(codigoId).map(cv -> {
            cv.setIntentos(cv.getIntentos() + 1);
            if (cv.getIntentos() >= maximo) cv.setUsado(true);
            codigoRepo.save(cv);
            return Math.max(0, maximo - cv.getIntentos());
        }).orElse(0);
    }
}
