package com.edutrack.modules.convenio.dto;
// Renovar un convenio: nueva fecha de fin (posterior a la actual y a hoy)
import jakarta.validation.constraints.NotNull;

import java.time.LocalDate;

public record RenovarConvenioRequest(@NotNull LocalDate fechaFin) {}
