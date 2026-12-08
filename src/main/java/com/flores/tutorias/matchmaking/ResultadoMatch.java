package com.flores.tutorias.matchmaking;

import java.util.List;

/** @param estudianteSinHorario true si no cargó clases: se lo trata como libre toda la jornada y se le avisa */
public record ResultadoMatch(List<Sugerencia> sugerencias, boolean estudianteSinHorario) {

    public ResultadoMatch limitar(int max) {
        return new ResultadoMatch(sugerencias.size() <= max ? sugerencias : sugerencias.subList(0, max),
                estudianteSinHorario);
    }
}
