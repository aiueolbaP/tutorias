package com.flores.tutorias.service;

import com.flores.tutorias.dto.BloqueForm;
import com.flores.tutorias.dto.FilaDia;
import com.flores.tutorias.horario.HorasLibres;
import com.flores.tutorias.horario.Intervalo;
import com.flores.tutorias.model.BloqueHorario;
import com.flores.tutorias.model.Materia;
import com.flores.tutorias.repository.BloqueHorarioRepository;
import com.flores.tutorias.repository.MateriaRepository;
import com.flores.tutorias.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;
import org.springframework.web.server.ResponseStatusException;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class HorarioService {

    // días con clases
    public static final List<DayOfWeek> DIAS = List.of(
            DayOfWeek.MONDAY, DayOfWeek.TUESDAY, DayOfWeek.WEDNESDAY,
            DayOfWeek.THURSDAY, DayOfWeek.FRIDAY, DayOfWeek.SATURDAY);

    private final BloqueHorarioRepository repo;
    private final UsuarioRepository usuarioRepo;
    private final MateriaRepository materiaRepo;

    public Long idDe(String email) {
        return usuarioRepo.findByEmail(email).orElseThrow().getId();
    }


    public List<Materia> materias() {              // opciones del dropdown
        return materiaRepo.findAll(Sort.by("nombre"));
    }

    public List<Materia> materiasCursadas(Long usuarioId) {
        return repo.materiasCursadas(usuarioId);
    }

    //Para generar la tabla de horario, cada fila es: diaSemana - lista de horarios
    public List<FilaDia> filas(Long usuarioId) {
        //crea el diccionario con dias - horarios
        //saca los horarios por id de usuario y agrupa por dia de semana
        Map<DayOfWeek, List<BloqueHorario>> porDia = repo.findByUsuarioId(usuarioId).stream()
                .collect(Collectors.groupingBy(BloqueHorario::getDiaSemana));

        //el .map aplica toda la funcion sobre cada día de lunes a sabado
        //bloques saca los dias del diccionario "porDia", obtiene los horarios de ese dia y los ordena por hora de inicio
        return DIAS.stream().map(dia -> {
            List<BloqueHorario> bloques = porDia.getOrDefault(dia, List.of()).stream()
                    .sorted(Comparator.comparing(BloqueHorario::getHoraInicio)).toList();
            //a los bloques los agarra y por cada bloque "b" lo hace un intervalo, crea un listado de esos intervalos
            //y aplica y calcula horas libres
            //Esto xq bloques inicialmente es de tipo BloqueHorario, para procesar como intervalo se lo transforma así
            // y queda de tipo Intervalo

            //Esto xq bloque horario es un model, es una tabla en la bdd sobre la cual aplican reglas de negocio
            // intervalo es un dto, significa que solo se va a procesar conforme sea necesario y no necesariamente aplican las reglas de negocio
            List<Intervalo> libres = HorasLibres.libres(bloques.stream()
                    .map(b -> new Intervalo(b.getHoraInicio(), b.getHoraFin())).toList());
            return new FilaDia(dia, nombreDia(dia), bloques, libres);
        }).toList();
    }

    /** Horas libres por día; es lo que consumirá el matchmaking (paso 3). */
    public Map<DayOfWeek, List<Intervalo>> libresPorDia(Long usuarioId) {
        return filas(usuarioId).stream().collect(Collectors.toMap(FilaDia::dia, FilaDia::libres));
    }

    @Transactional(readOnly = true)
    public BloqueForm obtenerForm(Long id, Long usuarioId) {
        BloqueHorario b = propio(id, usuarioId);
        BloqueForm f = new BloqueForm();
        f.setId(b.getId());
        f.setDiaSemana(b.getDiaSemana());
        f.setHoraInicio(b.getHoraInicio());
        f.setHoraFin(b.getHoraFin());
        f.setMateriaId(b.getMateria() == null ? null : b.getMateria().getId());
        return f;
    }

    /*
     * Validaciones en BACK-END: día permitido, fin > inicio, dentro de la jornada
     * y sin solaparse con otra clase del mismo usuario ese día.
     */
    public void validarNegocio(BloqueForm f, Long usuarioId, BindingResult r) {

        // si se manda el id de una materia que no existe, sea xq se borró por otro lado o se manipuló
        if (f.getMateriaId() != null && !materiaRepo.existsById(f.getMateriaId())) {
            r.rejectValue("materiaId", "invalida", "La materia seleccionada no existe");
        }

        if (!r.hasFieldErrors("diaSemana") && !DIAS.contains(f.getDiaSemana())) {
            r.rejectValue("diaSemana", "dia", "Solo se permiten clases de lunes a sábado");
        }
        if (r.hasFieldErrors("horaInicio") || r.hasFieldErrors("horaFin")) return;

        if (!f.getHoraFin().isAfter(f.getHoraInicio())) {
            r.rejectValue("horaFin", "rango", "La hora de fin debe ser posterior a la de inicio");
        } else if (f.getHoraInicio().isBefore(HorasLibres.APERTURA) || f.getHoraFin().isAfter(HorasLibres.CIERRE)) {
            r.rejectValue("horaInicio", "jornada",
                    "Debe estar dentro de la jornada " + HorasLibres.APERTURA + " - " + HorasLibres.CIERRE);
        } else if (!r.hasFieldErrors("diaSemana")
                && repo.haySolape(usuarioId, f.getDiaSemana(), f.getHoraInicio(), f.getHoraFin(),
                f.getId() == null ? -1L : f.getId())) {
            r.rejectValue("horaInicio", "solape", "Se solapa con otra clase de ese día");
        }
    }

    @Transactional
    public void guardar(BloqueForm f, Long usuarioId) {
        BloqueHorario b = (f.getId() == null) ? new BloqueHorario() : propio(f.getId(), usuarioId);
        if (f.getId() == null) {
            b.setUsuario(usuarioRepo.getReferenceById(usuarioId));
        }
        b.setDiaSemana(f.getDiaSemana());
        b.setHoraInicio(f.getHoraInicio());
        b.setHoraFin(f.getHoraFin());
        b.setMateria(f.getMateriaId() == null ? null : materiaRepo.getReferenceById(f.getMateriaId()));
        repo.save(b);
    }

    @Transactional
    public void eliminar(Long id, Long usuarioId) {
        repo.delete(propio(id, usuarioId));
    }

    // 404 si el bloque no existe O es de otro usuario
    private BloqueHorario propio(Long id, Long usuarioId) {
        return repo.findByIdAndUsuarioId(id, usuarioId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
    }

    private String nombreDia(DayOfWeek d) {
        String n = d.getDisplayName(TextStyle.FULL, Locale.of("es", "EC"));
        return n.substring(0, 1).toUpperCase() + n.substring(1);
    }

    // saca los bloques de un dia y ve si la franja cabe en las horas libres, si no cabe es xq choca con clases
    public boolean chocaConClases(Long usuarioId, LocalDate fecha, Intervalo franja) {
        List<Intervalo> ocupados = repo.findByUsuarioId(usuarioId).stream()
                .filter(b -> b.getDiaSemana() == fecha.getDayOfWeek())
                .map(b -> new Intervalo(b.getHoraInicio(), b.getHoraFin()))
                .toList();
        return !HorasLibres.cabe(HorasLibres.libres(ocupados), franja);
    }
}
