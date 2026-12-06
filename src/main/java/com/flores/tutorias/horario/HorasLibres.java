package com.flores.tutorias.horario;

import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;


public final class HorasLibres {

    public static final LocalTime APERTURA = LocalTime.of(7, 0);
    public static final LocalTime CIERRE = LocalTime.of(21, 50);

    private HorasLibres() {}

    /**Abre un cursor que empieza lo mas temprano (7am), va recorriendo los intervalos y verifica que cada bloque empiece
      después que el cursor. Después ve que el inicio del bloque sea antes que el cierre, y calcular como libre
     el espacio entre el cursor y el inicio del bloque (finHueco), despues mueve el cursor al final del mismo bloque.
     Al final, si ya no hay bloques y el cursor sigue antes del cierre, agarra eso como intervalo libre*/

    public static List<Intervalo> libres(List<Intervalo> ocupados) {
        List<Intervalo> ordenados = new ArrayList<>(ocupados);
        ordenados.sort(Comparator.comparing(Intervalo::inicio));

        List<Intervalo> libres = new ArrayList<>();
        LocalTime cursor = APERTURA;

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

    /** contador "i" para "a" y "j" para "b", mira cual de los 2 empieza más tarde para el inicio y cual de los 2 termina mas antes
     * para el fin, si "a" = (10-12) y "b" = (7-11), quedaria como
     * inicio = 10 y fin = 11
     * Si el inicio queda antes que el fin como el ejm, entonces hay intersección, si "b" fuera (7-9)
     * Entonces quedaria inicio = 10 y fin = 9, como el fin está antes que el inicio no hay intersección
     * Y solo avanza el que intervalo que termine más antes para ver si hay mas intersecciones dentro del mismo intervalo*/
    public static List<Intervalo> interseccion(List<Intervalo> a, List<Intervalo> b) {
        List<Intervalo> resultado = new ArrayList<>();
        int i = 0, j = 0;
        while (i < a.size() && j < b.size()) {
            LocalTime inicio = max(a.get(i).inicio(), b.get(j).inicio());
            LocalTime fin = min(a.get(i).fin(), b.get(j).fin());
            if (inicio.isBefore(fin)) {
                resultado.add(new Intervalo(inicio, fin));
            }

            if (a.get(i).fin().isBefore(b.get(j).fin())) i++; else j++;
        }
        return resultado;
    }

    /** Mira si el intervalo coincide con las horas libres */
    public static boolean cabe(List<Intervalo> libres, Intervalo candidato) {
        return libres.stream().anyMatch(l -> l.contiene(candidato));
    }

    private static LocalTime max(LocalTime x, LocalTime y) { return x.isAfter(y) ? x : y; }
    private static LocalTime min(LocalTime x, LocalTime y) { return x.isBefore(y) ? x : y; }
}
