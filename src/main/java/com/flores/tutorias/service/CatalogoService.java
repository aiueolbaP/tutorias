package com.flores.tutorias.service;

import com.flores.tutorias.dto.TarjetaTutoria;
import com.flores.tutorias.model.Tutoria;
import com.flores.tutorias.repository.InscripcionRepository;
import com.flores.tutorias.repository.TutoriaRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDateTime;
import java.util.*;

@Service
@RequiredArgsConstructor
public class CatalogoService {

    private final TutoriaRepository tutoriaRepo;
    private final InscripcionRepository inscripcionRepo;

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

    /** Una sola tarjeta, para refrescarla después de inscribirse. */
    public TarjetaTutoria tarjeta(Long tutoriaId, Long usuarioId) {
        Tutoria t = tutoriaRepo.findConDetalle(tutoriaId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND));
        return new TarjetaTutoria(t,
                (int) inscripcionRepo.countByTutoriaId(tutoriaId),
                inscripcionRepo.existsByTutoriaIdAndEstudianteId(tutoriaId, usuarioId));
    }
}