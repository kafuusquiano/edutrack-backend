package com.edutrack.common.exception;
// Excepción 429: se superó el límite de intentos
public class DemasiadasSolicitudesException extends RuntimeException {
    public DemasiadasSolicitudesException(String message) {
        super(message);
    }
}
