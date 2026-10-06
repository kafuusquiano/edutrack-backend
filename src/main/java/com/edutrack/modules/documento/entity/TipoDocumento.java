package com.edutrack.modules.documento.entity;
// Enum: CARTA_PRESENTACION, CONVENIO, INFORME_FINAL, OTRO
public enum TipoDocumento {
    CARTA_PRESENTACION("Carta de presentación"),
    CONVENIO("Convenio"),
    INFORME_FINAL("Informe final"),
    OTRO("Otro documento");

    public final String etiqueta;

    TipoDocumento(String etiqueta) {
        this.etiqueta = etiqueta;
    }

    /** Documentos que toda práctica debe tener (lista de pendientes del chat). */
    public static final TipoDocumento[] REQUERIDOS = {CARTA_PRESENTACION, CONVENIO, INFORME_FINAL};
}
