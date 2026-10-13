package com.edutrack.modules.comunicacion.dto;
// Datos de un aviso nuevo (los adjuntos llegan aparte, en el mismo multipart)
import com.edutrack.modules.comunicacion.entity.AlcanceAviso;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.time.LocalDate;
import java.util.List;

@Data
public class AvisoRequest {
    @NotBlank @Size(max = 150)
    private String titulo;

    @NotBlank @Size(max = 5000)
    private String cuerpo;

    @NotNull
    private AlcanceAviso alcance;

    // SELECCION: ids de las personas elegidas (estudiantes y, según el rol, empresas o supervisores)
    @Size(max = 500)
    private List<Long> estudianteIds;

    // CARRERA: nombre de la carrera
    @Size(max = 150)
    private String carrera;

    private boolean importante;

    private boolean requiereAccion;

    private LocalDate fechaLimite;
}
