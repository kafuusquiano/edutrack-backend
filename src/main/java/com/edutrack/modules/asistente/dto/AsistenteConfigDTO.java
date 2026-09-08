package com.edutrack.modules.asistente.dto;

import lombok.Data;

@Data
public class AsistenteConfigDTO {
    private Boolean puedeVerSolicitudes;
    private Boolean puedeVerHoras;
    private Boolean puedeVerDocumentos;
    private Boolean puedeVerUsuarios;
    private Boolean puedeCrearRegistros;
    private Boolean puedeCambiarEstados;
    private Boolean puedeEliminar;
}