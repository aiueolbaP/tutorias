package com.flores.tutorias.dto;

import com.flores.tutorias.horario.Intervalo;
import com.flores.tutorias.model.BloqueHorario;

import java.time.DayOfWeek;
import java.util.List;

/** Una fila de la tabla semanal: el día, sus clases y sus horas libres calculadas. */
public record FilaDia(DayOfWeek dia, String nombre, List<BloqueHorario> bloques, List<Intervalo> libres) {
}
