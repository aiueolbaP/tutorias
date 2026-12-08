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


@Service
@RequiredArgsConstructor
public class MatchmakingService {

    //las sugerencias van hasta 21 dias a futuro o 3 semanas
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

        // saca los ids de las materias
        //primero sava horarios, a cada bloque le saca la materia (nonNull) y a cada materia le saca el id
        Set<Long> misMateriaIds = estudiante.getBloques().stream()
                .map(BloqueHorario::getMateria)
                .filter(Objects::nonNull)
                .map(Materia::getId)
                .collect(Collectors.toSet());

        //si materias es vacio ya nd, si no consigue los tags de las materias y saca sus ids
        Set<Long> tagsMisMaterias = misMateriaIds.isEmpty()
                ? Set.of()
                : materiaRepo.conTagsPorIds(misMateriaIds).stream()
                        .flatMap(m -> m.getTags().stream())
                        .map(Tag::getId)
                        .collect(Collectors.toSet());

        // lo mismo pero con la carrera
        Set<Long> tagsCarrera = estudiante.getCarrera() == null
                ? Set.of()
                : carreraRepo.findConTagsById(estudiante.getCarrera().getId())
                        .map(c -> c.getTags().stream().map(Tag::getId).collect(Collectors.toSet()))
                        .orElse(Set.of());

        // saca las tutorias entre programadas entre hoy y hasta 3 semanas despues
        // que no sean propias del usuario
        LocalDate hoy = ahora.toLocalDate();
        List<Tutoria> candidatas = tutoriaRepo.candidatas(hoy, hoy.plusDays(HORIZONTE_DIAS), estudianteId);
        if (candidatas.isEmpty()) {
            //si no hay candidatos sale con un listado vacio y un bool que ve si el user tiene horario o no
            return new ResultadoMatch(List.of(), estudiante.getBloques().isEmpty());
        }

        // saca de cada tutoria el tutor, su id y lo guarda
        Set<Long> tutorIds = candidatas.stream().map(t -> t.getTutor().getId()).collect(Collectors.toSet());

        //el metodo del repo es un find normal pero no sobre un tutor especifico, sino sobre un listado de ids de tutores
        //entonces en vez de sacar los horarios de un solo tutor a partir de su id
        //saca los horarios de todos los tutores en una lista con sus ids
        //como saca de varios tutores agrupa por idUsuario
        Map<Long, List<BloqueHorario>> bloquesPorTutor = bloqueRepo.findByUsuarioIdIn(tutorIds).stream()
                .collect(Collectors.groupingBy(b -> b.getUsuario().getId()));

        // listado de los ids de las tutorias candidatas
        List<Long> tutoriaIds = candidatas.stream().map(Tutoria::getId).toList();

        //por cada fila sale un idTutoria - numero de inscritos
        Map<Long, Integer> inscritosPorTutoria = new HashMap<>();
        for (Object[] fila : inscripcionRepo.contarPorTutorias(tutoriaIds)) {
            inscritosPorTutoria.put((Long) fila[0], ((Number) fila[1]).intValue());
        }

        // aja
        List<Inscripcion> misInscripciones = inscripcionRepo.activasDeEstudiante(estudianteId, hoy);

        // el DatosMatch tiene todo lo que necesita el motor de matchmaking para funcionar
        // el estudiante a quien recomendar, los tags de sus materias y carrera,
        // tutorias candidatas (listado de todas las tutorias no del usuario practicamente)
        // los horarios de cada tutor de cada tutoria
        // cuantos inscritos tiene cada tutoria (no va a recomendar una tutoria sin cupos)
        // inscripciones actuales (no va a recomendar tutorias a las que ya está inscrito)
        // fechita actual
        DatosMatch datos = new DatosMatch(
                estudiante,
                tagsMisMaterias,
                tagsCarrera,
                candidatas,
                bloquesPorTutor,
                inscritosPorTutoria,
                misInscripciones,
                ahora);

        // aca esta la magia
        return MotorMatchmaking.sugerir(datos, modo, soloRelevantes);
    }
}
