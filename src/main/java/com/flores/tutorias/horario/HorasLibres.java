package com.flores.tutorias.horario;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Álgebra de intervalos del matchmaking (spec 2.1, pasos 2 y 3). Son funciones puras:
 * no tocan la base de datos, así que se prueban con tests unitarios simples.
 * Cada método trabaja con UN solo día; quien lo llame agrupa por día.
 */
public final class HorasLibres {

    public static final LocalTime APERTURA = LocalTime.of(7, 0);
    public static final LocalTime CIERRE = LocalTime.of(21, 0);

    private HorasLibres() {}

    /**
     * Horas libres = complemento de los bloques ocupados dentro de la jornada 07:00-21:00.
     * Tolera bloques desordenados, solapados o pegados, y que sobrepasen la jornada.
     */
    public static List<Intervalo> libres(List<Intervalo> ocupados) {
        List<Intervalo> ordenados = new ArrayList<>(ocupados);
        ordenados.sort(Comparator.comparing(Intervalo::inicio));

        List<Intervalo> libres = new ArrayList<>();
        LocalTime cursor = APERTURA; // hasta dónde hemos "consumido" el día

        for (Intervalo o : ordenados) {
            if (o.inicio().isAfter(cursor)) { // hay hueco antes de este bloque
                LocalTime finHueco = o.inicio().isBefore(CIERRE) ? o.inicio() : CIERRE;
                if (finHueco.isAfter(cursor)) {
                    libres.add(new Intervalo(cursor, finHueco));
                }
            }
            if (o.fin().isAfter(cursor)) {
                cursor = o.fin();
            }
        }
        if (cursor.isBefore(CIERRE)) {
            libres.add(new Intervalo(cursor, CIERRE));
        }
        return libres;
    }

    /** Intersección de dos listas de intervalos libres (ordenadas y sin solapes, como las que devuelve libres()). */
    public static List<Intervalo> interseccion(List<Intervalo> a, List<Intervalo> b) {
        List<Intervalo> resultado = new ArrayList<>();
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            LocalTime inicio = max(a.get(i).inicio(), b.get(j).inicio());
            LocalTime fin = min(a.get(i).fin(), b.get(j).fin());
            if (inicio.isBefore(fin)) {
                resultado.add(new Intervalo(inicio, fin));
            }
            // avanza el que termina primero
            if (a.get(i).fin().isBefore(b.get(j).fin())) i++; else j++;
        }
        return resultado;
    }

    /** ¿El candidato (una tutoría) cabe completo dentro de alguna hora libre? */
    public static boolean cabe(List<Intervalo> libres, Intervalo candidato) {
        return libres.stream().anyMatch(l -> l.contiene(candidato));
    }

    private static LocalTime max(LocalTime x, LocalTime y) { return x.isAfter(y) ? x : y; }
    private static LocalTime min(LocalTime x, LocalTime y) { return x.isBefore(y) ? x : y; }
}
