package com.flores.tutorias.service;

import com.flores.tutorias.dto.FiltroCatalogo;
import com.flores.tutorias.dto.ResultadoCatalogo;
import com.flores.tutorias.dto.TarjetaTutoria;
import com.flores.tutorias.model.Materia;
import com.flores.tutorias.model.Tutoria;
import com.flores.tutorias.repository.InscripcionRepository;
import com.flores.tutorias.repository.TutoriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.text.Normalizer;
import java.time.LocalDateTime;
import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CatalogoService {

    private final TutoriaRepository tutoriaRepo;
    private final InscripcionRepository inscripcionRepo;
    private final HorarioService horarioService;

    //Listado de TODAS las tutorias para la pagina principal
    public List<TarjetaTutoria> tarjetas(Long usuarioId) {
        LocalDateTime ahora = LocalDateTime.now(InscripcionService.ZONA);
        List<Tutoria> tutorias = tutoriaRepo.listarDisponibles(ahora.toLocalDate(), usuarioId).stream()
                .filter(t -> LocalDateTime.of(t.getFecha(), t.getHoraInicio()).isAfter(ahora))
                .toList();
        if (tutorias.isEmpty()) return List.of();

        // dos consultas en total, sin importar cuántas tarjetas haya (evita una consulta por tarjeta)
        Map<Long, Integer> inscritos = new HashMap<>();
        for (Object[] fila : inscripcionRepo.contarPorTutorias(tutorias.stream().map(Tutoria::getId).toList())) {
            inscritos.put((Long) fila[0], ((Number) fila[1]).intValue());
        }
        Set<Long> mias = new HashSet<>(inscripcionRepo.idsTutoriasDe(usuarioId));

        return tutorias.stream()
                .map(t -> new TarjetaTutoria(t, inscritos.getOrDefault(t.getId(), 0), mias.contains(t.getId())))
                .toList();
    }

    // crea la tarjeta a partir de la tutoria
    // le pasa como dato la tutoria,
    // la cuenta de cuantas inscripciones hay en esa tutoria (cupos)
    // y verifica si existe la suscripcion a la tutoria por parte del usuario para dar true en el (inscrito)
    public TarjetaTutoria tarjeta(Long tutoriaId, Long usuarioId) {
        Tutoria t = tutoriaRepo.findConDetalle(tutoriaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new TarjetaTutoria(t,
                (int) inscripcionRepo.countByTutoriaId(tutoriaId),
                inscripcionRepo.existsByTutoriaIdAndEstudianteId(tutoriaId, usuarioId));
    }

    public ResultadoCatalogo catalogo(Long usuarioId, FiltroCatalogo filtro) {
        List<Materia> mias = horarioService.materiasCursadas(usuarioId);
        // devuelve true si filtro.todas es F (se ESTÁ FILTRANDO) y mias no está vacio (tengo materias)
        boolean soloMias = !filtro.todas() && !mias.isEmpty();
        // del listado de materias, les saca su id y vuelve un set
        Set<Long> idsMias = mias.stream().map(Materia::getId).collect(Collectors.toSet());
        String q = normalizar(filtro.q());

        //Estas son las tutorias que quedan despues de aplicar el filtro
        //el filter evalua cada condicion y se queda con lo que sea true por cada "c"
        List<TarjetaTutoria> tarjetas = tarjetas(usuarioId).stream()
                //si solo mias es f o si el card contiene el id de mis materias
                .filter(c -> !soloMias || idsMias.contains(c.tutoria().getMateria().getId()))
                //query (q) vacio, que la materia se llame como "q" o que el titulo de la tutoria tenga "q"
                .filter(c -> q.isEmpty()
                        || normalizar(c.tutoria().getMateria().getNombre()).contains(q)
                        || normalizar(c.tutoria().getTitulo()).contains(q))
                //sin tags o que coincida con los del filtro
                .filter(c -> filtro.tagIds().isEmpty()
                        || c.tutoria().getMateria().getTags().stream()
                        .anyMatch(tag -> filtro.tagIds().contains(tag.getId())))
                .toList();

        return new ResultadoCatalogo(tarjetas, soloMias, mias);
    }

    // minúsculas y sin tildes: "Cálculo" y "calculo" son lo mismo para la búsqueda
    private String normalizar(String s) {
        if (s == null) return "";
        return Normalizer.normalize(s.trim().toLowerCase(), Normalizer.Form.NFD).replaceAll("\\p{M}", "");
    }
}