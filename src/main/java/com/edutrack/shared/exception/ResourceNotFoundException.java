package com.edutrack.shared.exception;
// Excepción 404: recurso no encontrado
public class ResourceNotFoundException extends RuntimeException {

    private static final long serialVersionUID = 1L;
    public ResourceNotFoundException(String message) {
        super(message);
    }
}