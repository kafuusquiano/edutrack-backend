package com.edutrack.common.exception;
// Excepción 404: recurso no encontrado
public class ResourceNotFoundException extends RuntimeException {
    public ResourceNotFoundException(String message) {
        super(message);
    }
}