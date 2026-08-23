package com.edutrack.common.util;
// Utilidades de manejo de fechas y zonas horarias

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

public class DateUtils {

    private static final DateTimeFormatter DATE_FORMAT     = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final DateTimeFormatter DATETIME_FORMAT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private DateUtils() {}

    public static String formatDate(LocalDate date) {
        return date != null ? date.format(DATE_FORMAT) : "";
    }

    public static String formatDateTime(LocalDateTime dateTime) {
        return dateTime != null ? dateTime.format(DATETIME_FORMAT) : "";
    }

    public static long diasRestantes(LocalDate fechaFin) {
        return LocalDate.now().until(fechaFin).getDays();
    }

    public static boolean estaVencido(LocalDate fechaFin) {
        return fechaFin.isBefore(LocalDate.now());
    }

    public static boolean estaProximoAVencer(LocalDate fechaFin, int diasLimite) {
        LocalDate limite = LocalDate.now().plusDays(diasLimite);
        return fechaFin.isBefore(limite) && !estaVencido(fechaFin);
    }
}