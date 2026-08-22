package com.edutrack.common.exception;
// Excepción 400: datos inválidos
public class BadRequestException extends RuntimeException {
    public BadRequestException(String message) {
        super(message);
    }
}