package com.flores.tutorias.horario;

import java.time.Duration;
import java.time.LocalTime;
import java.util.Objects;

/** Rango de horas [inicio, fin) dentro de un mismo día. Inmutable y siempre válido (fin > inicio). */
public record Intervalo(LocalTime inicio, LocalTime fin) {

    public Intervalo {
        Objects.requireNonNull(inicio, "inicio");
        Objects.requireNonNull(fin, "fin");
        if (!fin.isAfter(inicio)) {
            throw new IllegalArgumentException("El fin debe ser posterior al inicio: " + inicio + " - " + fin);
        }
    }

    //para crear un intervalo desde 2 horas
    public static Intervalo de(int horaInicio, int horaFin) {
        return new Intervalo(LocalTime.of(horaInicio, 0), LocalTime.of(horaFin, 0));
    }

    /** ¿Este intervalo contiene por completo al otro? (ej: una hora libre contiene a una tutoría) */
    public boolean contiene(Intervalo otro) {
        return !otro.inicio.isBefore(inicio) && !otro.fin.isAfter(fin);
    }

    //si "a" empieza antes que "b" termine, pero "b" empieza antes que "a" termine, chocan
    public boolean seSolapaCon(Intervalo otro) {
        return inicio.isBefore(otro.fin) && otro.inicio.isBefore(fin);
    }

    public long minutos() {
        return Duration.between(inicio, fin).toMinutes();
    }

    public String etiqueta() {
        return inicio + " - " + fin; // LocalTime.toString() ya da "07:00"
    }
}
