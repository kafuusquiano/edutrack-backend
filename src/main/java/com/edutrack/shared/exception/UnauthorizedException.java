package com.edutrack.shared.exception;
// Excepción 403: acceso denegado
public class UnauthorizedException extends RuntimeException {
    public UnauthorizedException(String message) {
        super(message);
    }
}