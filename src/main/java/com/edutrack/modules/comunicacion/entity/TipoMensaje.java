package com.edutrack.modules.comunicacion.entity;

public enum TipoMensaje {
    TEXTO,
    SOLICITUD_DOCUMENTO,  // "Falta tu informe final": el estudiante lo entrega desde el propio mensaje
    SISTEMA               // eventos automáticos (documento entregado)
}
