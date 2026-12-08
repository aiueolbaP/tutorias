package com.flores.tutorias.matchmaking;

import com.flores.tutorias.dto.TarjetaTutoria;
import com.flores.tutorias.model.Tutoria;

import java.util.List;

/**
 * Una tutoría sugerida.
 *
 * @param nivel 1 = materia que cursa, 2 = comparte tags con ellas, 3 = comparte tags con su carrera
 *              los niveles son como prioridad, donde 1 es el mas alto (directamente la misma materia)
 *              y 3 el mas bajo (comparte tag con la carrera, puede que sea o no)
 */
public record Sugerencia(Tutoria tutoria, int inscritos, int puntaje, boolean encaja, int nivel, List<String> razones) {

    /** Para pintarla con la misma tarjeta del catálogo (nunca está inscrito: ya se descartó). */
    public TarjetaTutoria tarjeta() {
        return new TarjetaTutoria(tutoria, inscritos, false);
    }
}
