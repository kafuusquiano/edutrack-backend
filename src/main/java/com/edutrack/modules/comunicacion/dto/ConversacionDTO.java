package com.edutrack.modules.comunicacion.dto;
// Una conversación: resumen para la lista y, al abrirla, sus mensajes y participantes
import com.edutrack.modules.comunicacion.entity.CanalConversacion;
import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ConversacionDTO {
    private Long solicitudId;
    private CanalConversacion canal;
    private String titulo;              // con quién se habla
    private String subtitulo;           // empresa, carrera…
    private String fotoPerfil;
    private String estadoSolicitud;
    private boolean soloLectura;
    private String ultimoMensaje;
    private LocalDateTime ultimoMensajeEn;
    private long noLeidos;

    // Solo al abrirla
    private List<MensajeDTO> mensajes;
    private Boolean hayMasAnteriores;
    private List<Participante> participantes;
    private Boolean puedeSolicitarDocumentos;
    private Long vistoHastaId;          // hasta qué mensaje leyó alguien más ("visto")

    public record Participante(Long id, String nombre, String rol, String fotoPerfil) {}
}
