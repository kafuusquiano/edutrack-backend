package com.edutrack.shared.exception;
// Excepción 403: acceso denegado
public class UnauthorizedException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    public UnauthorizedException(String message) {
        super(message);
    }
}