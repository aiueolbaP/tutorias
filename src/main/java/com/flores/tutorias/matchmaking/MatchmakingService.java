package com.flores.tutorias.matchmaking;

import com.flores.tutorias.model.*;
import com.flores.tutorias.repository.*;
import com.flores.tutorias.service.InscripcionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Carga de datos del matchmaking (spec 2.1, paso 1) y ejecución en memoria sobre entidades ya cargadas.
 * Todas las consultas se hacen por lotes (sin ninguna dentro de un bucle).
 */
@Service
@RequiredArgsConstructor
public class MatchmakingService {

    /** Horizonte por defecto de las sugerencias: 3 semanas (21 días). */
    public static final int HORIZONTE_DIAS = 21;

    private final UsuarioRepository usuarioRepo;
    private final MateriaRepository materiaRepo;
    private final CarreraRepository carreraRepo;
    private final TutoriaRepository tutoriaRepo;
    private final BloqueHorarioRepository bloqueRepo;
    private final InscripcionRepository inscripcionRepo;

    @Transactional(readOnly = true)
    public ResultadoMatch sugerir(Long estudianteId, ModoMatch modo, boolean soloRelevantes) {
        return sugerir(estudianteId, modo, soloRelevantes, LocalDateTime.now(InscripcionService.ZONA));
    }

    /** Sobrecarga con reloj explícito para pruebas reproducibles. */
    @Transactional(readOnly = true)
    public ResultadoMatch sugerir(Long estudianteId, ModoMatch modo, boolean soloRelevantes, LocalDateTime ahora) {
        // 1. Estudiante con sus bloques, la materia de cada bloque y su carrera (EntityGraph)
        Usuario estudiante = usuarioRepo.findConHorarioById(estudianteId).orElseThrow();

        // 2a. Tags de las materias que cursa (separada para no multiplicar filas con bloques)
        Set<Long> misMateriaIds = estudiante.getBloques().stream()
                .map(BloqueHorario::getMateria)
                .filter(Objects::nonNull)
                .map(Materia::getId)
                .collect(Collectors.toSet());

        Set<Long> tagsMisMaterias = misMateriaIds.isEmpty()
                ? Set.of()
                : materiaRepo.conTagsPorIds(misMateriaIds).stream()
                        .flatMap(m -> m.getTags().stream())
                        .map(Tag::getId)
                        .collect(Collectors.toSet());

        // 2b. Tags de su carrera
        Set<Long> tagsCarrera = estudiante.getCarrera() == null
                ? Set.of()
                : carreraRepo.findConTagsById(estudiante.getCarrera().getId())
                        .map(c -> c.getTags().stream().map(Tag::getId).collect(Collectors.toSet()))
                        .orElse(Set.of());

        // 3. Tutorías candidatas (PROGRAMADA, hoy..hoy+21d, tutor distinto del estudiante) con materia, tags y tutor
        LocalDate hoy = ahora.toLocalDate();
        List<Tutoria> candidatas = tutoriaRepo.candidatas(hoy, hoy.plusDays(HORIZONTE_DIAS), estudianteId);
        if (candidatas.isEmpty()) {
            return new ResultadoMatch(List.of(), estudiante.getBloques().isEmpty());
        }

        // 4. Bloques de todos los tutores involucrados en una sola consulta (sin multiplicar tutoría x tags x bloques)
        Set<Long> tutorIds = candidatas.stream().map(t -> t.getTutor().getId()).collect(Collectors.toSet());
        Map<Long, List<BloqueHorario>> bloquesPorTutor = bloqueRepo.findByUsuarioIdIn(tutorIds).stream()
                .collect(Collectors.groupingBy(b -> b.getUsuario().getId()));

        // 5. Inscritos por tutoría (consulta agrupada)
        List<Long> tutoriaIds = candidatas.stream().map(Tutoria::getId).toList();
        Map<Long, Integer> inscritosPorTutoria = new HashMap<>();
        for (Object[] fila : inscripcionRepo.contarPorTutorias(tutoriaIds)) {
            inscritosPorTutoria.put((Long) fila[0], ((Number) fila[1]).intValue());
        }

        // 6. Mis inscripciones activas, con su tutoría
        List<Inscripcion> misInscripciones = inscripcionRepo.activasDeEstudiante(estudianteId, hoy);

        DatosMatch datos = new DatosMatch(
                estudiante,
                tagsMisMaterias,
                tagsCarrera,
                candidatas,
                bloquesPorTutor,
                inscritosPorTutoria,
                misInscripciones,
                ahora);

        return MotorMatchmaking.sugerir(datos, modo, soloRelevantes);
    }
}
