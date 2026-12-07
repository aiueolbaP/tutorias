package com.flores.tutorias.service;

import com.flores.tutorias.horario.Intervalo;
import com.flores.tutorias.model.EstadoTutoria;
import com.flores.tutorias.model.Inscripcion;
import com.flores.tutorias.model.Tutoria;
import com.flores.tutorias.repository.InscripcionRepository;
import com.flores.tutorias.repository.TutoriaRepository;
import com.flores.tutorias.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

@Service
@RequiredArgsConstructor
public class InscripcionService {

    public static final ZoneId ZONA = ZoneId.of("America/Guayaquil");

    private final InscripcionRepository inscripcionRepo;
    private final TutoriaRepository tutoriaRepo;
    private final UsuarioRepository usuarioRepo;
    private final HorarioService horarioService;

    public List<Inscripcion> listar(Long estudianteId) {
        return inscripcionRepo.listarDeEstudiante(estudianteId);
    }

    //Posibles errores devueltos como strings, si no hay error, guarda la inscripcion y retorna un null para el string
    @Transactional
    public String inscribir(Long tutoriaId, Long estudianteId) {
        Tutoria t = tutoriaRepo.findByIdForUpdate(tutoriaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));

        //aja
        if (t.getEstado() != EstadoTutoria.PROGRAMADA) {
            return "Esta tutoría fue cancelada";
        }
        //ve si empieza antes o después de hora actual
        if (!LocalDateTime.of(t.getFecha(), t.getHoraInicio()).isAfter(LocalDateTime.now(ZONA))) {
            return "Esta tutoría ya comenzó o terminó";
        }
        //compara id del tutor con el del estudiante
        if (t.getTutor().getId().equals(estudianteId)) {
            return "No puedes inscribirte en tu propia tutoría";
        }
        //busca en el repo si ya hay una inscripcion para la tutoria con el id del usuario
        if (inscripcionRepo.existsByTutoriaIdAndEstudianteId(tutoriaId, estudianteId)) {
            return "Ya estás inscrito en esta tutoría";
        }
        //mira si hay tantas inscripciones como cupos, en teoria no deberian haber mas inscripciones que cupos pero
        //por si acasito
        if (inscripcionRepo.countByTutoriaId(tutoriaId) >= t.getCupo()) {
            return "Ya no quedan cupos";
        }

        //el chocaConClases ya está explicado en su lado
        if (horarioService.chocaConClases(estudianteId, t.getFecha(),
                new Intervalo(t.getHoraInicio(), t.getHoraFin()))) {
            return "La tutoría se cruza con tus clases";
        }
        //casi que lo mismo que chocaConClases pero no clases sino tutorias
        if (inscripcionRepo.haySolape(estudianteId, t.getFecha(), t.getHoraInicio(), t.getHoraFin())) {
            return "Ya tienes otra tutoría inscrita en ese horario";
        }

        //crea la inscripcion y retorna null el string
        Inscripcion i = new Inscripcion();
        i.setTutoria(t);
        i.setEstudiante(usuarioRepo.getReferenceById(estudianteId));
        i.setFechaInscripcion(LocalDateTime.now(ZONA));
        inscripcionRepo.save(i);
        return null;
    }

    //Cancela si no ha empezado aún
    @Transactional
    public String cancelar(Long tutoriaId, Long estudianteId) {
        Inscripcion i = inscripcionRepo.findByTutoriaIdAndEstudianteId(tutoriaId, estudianteId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        Tutoria t = i.getTutoria();
        if (!LocalDateTime.of(t.getFecha(), t.getHoraInicio()).isAfter(LocalDateTime.now(ZONA))) {
            return "No puedes cancelar una tutoría que ya comenzó";
        }
        inscripcionRepo.delete(i);
        return null;
    }
}