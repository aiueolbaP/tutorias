package com.flores.tutorias.matchmaking;

import com.flores.tutorias.model.BloqueHorario;
import com.flores.tutorias.model.Inscripcion;
import com.flores.tutorias.model.Tutoria;
import com.flores.tutorias.model.Usuario;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Todo lo que el motor necesita, ya cargado. El motor no toca la base de datos.
 *
 * @param estudiante         con sus bloques (y la materia de cada bloque) cargados
 * @param tagsMisMaterias    ids de los tags de las materias que cursa
 * @param tagsCarrera        ids de los tags de su carrera
 * @param candidatas         tutorías candidatas, con materia, tags y tutor cargados
 * @param bloquesPorTutor    bloques de clase de cada tutor involucrado (id del tutor a sus bloques)
 * @param inscritosPorTutoria cantidad de inscritos por tutoría
 * @param misInscripciones   inscripciones activas del estudiante, con su tutoría
 * @param ahora              momento de referencia, ya en la zona horaria de Ecuador
 */
public record DatosMatch(
        Usuario estudiante,
        Set<Long> tagsMisMaterias,
        Set<Long> tagsCarrera,
        List<Tutoria> candidatas,
        Map<Long, List<BloqueHorario>> bloquesPorTutor,
        Map<Long, Integer> inscritosPorTutoria,
        List<Inscripcion> misInscripciones,
        LocalDateTime ahora) {
}
