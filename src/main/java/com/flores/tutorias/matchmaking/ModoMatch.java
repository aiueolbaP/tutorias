package com.flores.tutorias.matchmaking;

/** Qué hace el motor con una tutoría que no cabe en las horas libres de ambos. */
public enum ModoMatch {
    /** Panel "Sugerir en mis horas libres": la tutoría que no encaja se descarta. */
    ESTRICTO,
    /** Home: se muestra igual, con menos puntos, para que quede debajo de las que sí encajan. */
    PRIORIZAR
}
