package com.flores.tutorias.service;

import com.flores.tutorias.dto.TutoriaForm;
import com.flores.tutorias.model.*;
import com.flores.tutorias.repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;

import com.flores.tutorias.horario.HorasLibres;
import com.flores.tutorias.horario.Intervalo;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

@Service
@RequiredArgsConstructor
public class TutoriaService {

    private final TutoriaRepository tutoriaRepo;
    private final MateriaRepository materiaRepo;
    private final UsuarioRepository usuarioRepo;
    private final CarreraRepository carreraRepo;
    private final BloqueHorarioRepository bloqueRepo;
    private final InscripcionRepository inscripcionRepo;

    public List<Tutoria> listar() {
        return tutoriaRepo.listar();
    }


    public List<Usuario> tutores() {
        return usuarioRepo.findByRolAndActivoTrueOrderByNombre(Rol.TUTOR);
    }

    public List<Carrera> carreras() {
        return carreraRepo.findAll(Sort.by("nombre"));
    }


    public List<Materia> materiasPorCarrera(Long carreraId) {
        return carreraId == null ? materiaRepo.findAll(Sort.by("nombre")) : materiaRepo.porCarrera(carreraId);
    }

    public TutoriaForm obtenerForm(Long id) {
        Tutoria t = tutoriaRepo.findById(id).orElseThrow();
        TutoriaForm f = new TutoriaForm();
        f.setId(t.getId());
        f.setTitulo(t.getTitulo());
        f.setDescripcion(t.getDescripcion());
        f.setMateriaId(t.getMateria().getId());
        f.setTutorId(t.getTutor().getId());
        f.setFecha(t.getFecha());
        f.setHoraInicio(t.getHoraInicio());
        f.setHoraFin(t.getHoraFin());
        f.setCupo(t.getCupo());
        f.setEnlaceReunion(t.getEnlaceReunion());
        f.setDireccionFisica(t.getDireccionFisica());
        return f;
    }

    //practicamente la mayoria, si no todos los errores q pueden haber
    public void validarNegocio(TutoriaForm f, BindingResult r) {
        // la tutoría que se está editando (null si es nueva) y cuántos inscritos tiene
        Tutoria actual = (f.getId() == null) ? null : tutoriaRepo.findById(f.getId()).orElse(null);
        long inscritos = (actual == null) ? 0 : inscripcionRepo.countByTutoriaId(actual.getId());

        if (f.getMateriaId() != null && !materiaRepo.existsById(f.getMateriaId())) {
            r.rejectValue("materiaId", "invalida", "La materia seleccionada no existe");
        }

        // el tutor debe existir, estar activo y tener rol TUTOR, si se edita sin cambiar de tutor
        // no se vuelve a exigir (un tutor desactivado después no debe impedir corregir su tutoría)
        boolean mismoTutor = actual != null && actual.getTutor().getId().equals(f.getTutorId());
        if (f.getTutorId() != null && !mismoTutor) {
            Usuario tutor = usuarioRepo.findById(f.getTutorId()).orElse(null);
            if (tutor == null || tutor.getRol() != Rol.TUTOR || !tutor.isActivo()) {
                r.rejectValue("tutorId", "invalido", "El tutor no existe o no está activo");
            }
        }

        // si editas sin tocar el cuándo, no se revalidan las reglas de fecha y horario
        boolean horarioSinCambios = mismoTutor
                && Objects.equals(actual.getFecha(), f.getFecha())
                && Objects.equals(actual.getHoraInicio(), f.getHoraInicio())
                && Objects.equals(actual.getHoraFin(), f.getHoraFin());

        if (!horarioSinCambios) {
            if (!r.hasFieldErrors("fecha") && f.getFecha().isBefore(LocalDate.now(InscripcionService.ZONA))) {
                r.rejectValue("fecha", "pasada", "La fecha no puede estar en el pasado");
            }

            if (!r.hasFieldErrors("horaInicio") && !r.hasFieldErrors("horaFin")) {
                LocalTime ini = f.getHoraInicio(), fin = f.getHoraFin();
                boolean fechaYTutorOk = !r.hasFieldErrors("fecha") && !r.hasFieldErrors("tutorId")
                        && f.getTutorId() != null;
                if (!fin.isAfter(ini)) {
                    r.rejectValue("horaFin", "rango", "La hora de fin debe ser posterior a la de inicio");
                } else if (ini.isBefore(HorasLibres.APERTURA) || fin.isAfter(HorasLibres.CIERRE)) {
                    r.rejectValue("horaInicio", "jornada",
                            "Debe estar dentro de la jornada " + HorasLibres.APERTURA + " - " + HorasLibres.CIERRE);
                } else if (fechaYTutorOk
                        && tutoriaRepo.haySolape(f.getTutorId(), f.getFecha(), ini, fin,
                        f.getId() == null ? -1L : f.getId())) {
                    r.rejectValue("horaInicio", "solape", "El tutor ya tiene una tutoría en ese horario");
                } else if (fechaYTutorOk
                        && chocaConClases(f.getTutorId(), f.getFecha(), new Intervalo(ini, fin))) {
                    r.rejectValue("horaInicio", "clases", "El horario choca con las clases del tutor ese día");
                }
            }
        }

        // con inscritos: el cupo no baja de los inscritos y el "qué / quién / cuándo" queda congelado,
        // porque cambiarlo obligaría a revalidar a cada inscrito contra sus clases
        if (inscritos > 0) {
            if (!r.hasFieldErrors("cupo") && f.getCupo() != null && f.getCupo() < inscritos) {
                r.rejectValue("cupo", "inscritos", "El cupo no puede ser menor que los " + inscritos + " inscritos");
            }
            if (!r.hasFieldErrors("materiaId") && !Objects.equals(actual.getMateria().getId(), f.getMateriaId())) {
                r.rejectValue("materiaId", "bloqueada", "Con inscritos no se puede cambiar la materia");
            }
            if (!r.hasFieldErrors("tutorId") && !mismoTutor) {
                r.rejectValue("tutorId", "bloqueada", "Con inscritos no se puede cambiar el tutor");
            }
            if (!r.hasFieldErrors("fecha") && !Objects.equals(actual.getFecha(), f.getFecha())) {
                r.rejectValue("fecha", "bloqueada", "Con inscritos no se puede cambiar la fecha; cancela y publica otra");
            }
            if (!r.hasFieldErrors("horaInicio") && !r.hasFieldErrors("horaFin")
                    && (!Objects.equals(actual.getHoraInicio(), f.getHoraInicio())
                    || !Objects.equals(actual.getHoraFin(), f.getHoraFin()))) {
                r.rejectValue("horaInicio", "bloqueada", "Con inscritos no se puede cambiar el horario; cancela y publica otra");
            }
        }

        if (!r.hasFieldErrors("enlaceReunion") && !esHttps(f.getEnlaceReunion())) {
            r.rejectValue("enlaceReunion", "enlace", "Debe ser un enlace https:// válido");
        }
    }

    //estructura del enlace, el getscheme ve que sea https y no ftp:// o file://, javascript:, etc
    //host ve que exista el dominio como zoom.us o meet.google.com por ejm
    private boolean esHttps(String enlace) {
        try {
            URI u = URI.create(enlace.trim());
            return "https".equalsIgnoreCase(u.getScheme()) && u.getHost() != null;
        } catch (IllegalArgumentException e) {
            return false;
        }
    }

    // devuelve un mensaje de error, o null si se guardó
    // al editar toma el mismo bloqueo que la inscripción y repite la comprobación del cupo bajo ese bloqueo,
    // así una inscripción simultánea no puede dejar el cupo por debajo de los inscritos
    @Transactional
    public String guardar(TutoriaForm f) {
        Tutoria t;
        if (f.getId() == null) {
            t = new Tutoria();
        } else {
            t = tutoriaRepo.findByIdForUpdate(f.getId()).orElseThrow();
            long inscritos = inscripcionRepo.countByTutoriaId(t.getId());
            if (f.getCupo() < inscritos) {
                return "El cupo no puede ser menor que los " + inscritos + " inscritos";
            }
        }
        t.setTitulo(f.getTitulo().trim());
        t.setDescripcion(f.getDescripcion());
        t.setMateria(materiaRepo.getReferenceById(f.getMateriaId()));
        t.setTutor(usuarioRepo.getReferenceById(f.getTutorId()));
        t.setFecha(f.getFecha());
        t.setHoraInicio(f.getHoraInicio());
        t.setHoraFin(f.getHoraFin());
        t.setCupo(f.getCupo());
        t.setEnlaceReunion(f.getEnlaceReunion().trim());
        t.setDireccionFisica(f.getDireccionFisica() == null || f.getDireccionFisica().isBlank()
                ? null : f.getDireccionFisica().trim());
        tutoriaRepo.save(t);
        f.setId(t.getId()); // para que quien llama sepa qué fila se creó
        return null;
    }

    // solo borra si no hay nadie inscrito
    @Transactional
    public String eliminar(Long id) {
        // se bloquea la fila: una inscripción simultánea espera a que terminemos
        Tutoria t = tutoriaRepo.findByIdForUpdate(id).orElse(null);
        if (t == null) return null;
        long n = inscripcionRepo.countByTutoriaId(id);
        if (n > 0) {
            return "No se puede eliminar: tiene " + n + " inscrito(s). Usa Cancelar para avisarles";
        }
        tutoriaRepo.delete(t);
        return null;
    }

    // a ver si la tutoria entra en las horas libres ese dia
    private boolean chocaConClases(Long tutorId, LocalDate fecha, Intervalo tutoria) {
        List<Intervalo> ocupados = bloqueRepo.findByUsuarioId(tutorId).stream()
                .filter(b -> b.getDiaSemana() == fecha.getDayOfWeek())
                .map(b -> new Intervalo(b.getHoraInicio(), b.getHoraFin()))
                .toList();
        return !HorasLibres.cabe(HorasLibres.libres(ocupados), tutoria);
    }


    //saca id
    public Long idDe(String email) {
        return usuarioRepo.findByEmail(email).orElseThrow().getId();
    }

    //saca materias
    public List<Materia> materias() {
        return materiasPorCarrera(null);
    }

    //saca tutorias de un tutor
    public List<Tutoria> listarDeTutor(Long tutorId) {
        return tutoriaRepo.listarDeTutor(tutorId);
    }

    // la tutoría propia con su detalle (404 si es de otro tutor)
    public Tutoria obtenerPropia(Long id, Long tutorId) {
        return propia(id, tutorId);
    }

    //saca el form
    public TutoriaForm obtenerFormDeTutor(Long id, Long tutorId) {
        propiaEditable(id, tutorId);
        return obtenerForm(id);
    }

    // @Valid en el controller valida que el form venga completo, pero el id del tutor no puede venir del form
    // asi que recibe el form, ve que sea propio del usuario y le asigna el idTutor, DESPUES manda a validar
    public void validarNegocioDeTutor(TutoriaForm f, Long tutorId, BindingResult r) {
        if (f.getId() != null) propiaEditable(f.getId(), tutorId); // 404 si es de otro
        f.setTutorId(tutorId);
        validarNegocio(f, r);
    }

    // si tiene id no null y es propia, llena el campo de tutor que no va en el form con el propio
    // el id de tutor no va en el form de tutoria xq aja seguridad
    @Transactional
    public String guardarDeTutor(TutoriaForm f, Long tutorId) {
        if (f.getId() != null) propiaEditable(f.getId(), tutorId);
        f.setTutorId(tutorId);
        return guardar(f);
    }

    //no elimina pero marca como cancelada
    @Transactional
    public void cancelar(Long id, Long tutorId) {
        propia(id, tutorId).setEstado(EstadoTutoria.CANCELADA);
    }

    // para q no saque tutorias de otras personas
    private Tutoria propia(Long id, Long tutorId) {
        return tutoriaRepo.findByIdAndTutorId(id, tutorId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    // devuelve la propia tutoria si no está cancelada
    private Tutoria propiaEditable(Long id, Long tutorId) {
        Tutoria t = propia(id, tutorId);
        if (t.getEstado() == EstadoTutoria.CANCELADA) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "La tutoría está cancelada");
        }
        return t;
    }

    // saca cuantos incritos por tutoria pasando el id
    public long inscritos(Long tutoriaId) {
        return inscripcionRepo.countByTutoriaId(tutoriaId);
    }

    // saca numero de inscritos pero por cada tutoria
    public Map<Long, Integer> inscritosPor(List<Tutoria> tutorias) {
        Map<Long, Integer> mapa = new HashMap<>();
        if (tutorias.isEmpty()) return mapa;
        //map vacio al principio
        //contarPorTutorias saca una fila de idTutoria - num inscritos, esto mapea cada fila al "mapa"
        for (Object[] fila : inscripcionRepo.contarPorTutorias(tutorias.stream().map(Tutoria::getId).toList())) {
            mapa.put((Long) fila[0], ((Number) fila[1]).intValue());
        }
        return mapa;
    }

    // para cancelar desde el panel de admin, no de tutor
    @Transactional
    public void cancelarComoAdmin(Long id) {
        tutoriaRepo.findById(id)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND))
                .setEstado(EstadoTutoria.CANCELADA);
    }

}
