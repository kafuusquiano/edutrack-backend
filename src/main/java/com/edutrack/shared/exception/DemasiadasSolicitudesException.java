package com.edutrack.shared.exception;
// Excepción 429: se superó el límite de intentos
public class DemasiadasSolicitudesException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    public DemasiadasSolicitudesException(String message) {
        super(message);
    }
}
