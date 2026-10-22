package com.edutrack.modules.asistente.dto;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ChatResponse {
    private String respuesta;
    private String accionEjecutada; // null si solo fue consulta
    private List<Fuente> fuentes;   // páginas consultadas con la búsqueda de Google (null si no buscó)
}