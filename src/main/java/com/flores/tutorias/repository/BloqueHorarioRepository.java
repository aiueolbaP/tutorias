package com.flores.tutorias.repository;

import com.flores.tutorias.model.BloqueHorario;
import com.flores.tutorias.model.Materia;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface BloqueHorarioRepository extends JpaRepository<BloqueHorario, Long> {

    //para traer la materia en la misma consulta
    @Query("select b from BloqueHorario b left join fetch b.materia where b.usuario.id = :usuarioId")
    List<BloqueHorario> findByUsuarioId(@Param("usuarioId") Long usuarioId);

    Optional<BloqueHorario> findByUsuarioIdAndDiaSemanaAndHoraInicioAndHoraFin(
            Long usuarioId, DayOfWeek dia, LocalTime inicio, LocalTime fin);

    //para las materias que cursa el usuario
    @Query("""
        select distinct m from BloqueHorario b join b.materia m
        where b.usuario.id = :usuarioId order by m.nombre""")
    List<Materia> materiasCursadas(@Param("usuarioId") Long usuarioId);

    // se busca por id y usuario
    Optional<BloqueHorario> findByIdAndUsuarioId(Long id, Long usuarioId);

    // si se está ingresando el bloque "a", revisa si hay un bloque "b" que empiece antes q termine "a"
    // o si "a" empieza antes que termine "b"
    // por lo general el idExcluir es el mismo para que no se compare con si mismo
    @Query("""
            select count(b) > 0 from BloqueHorario b
            where b.usuario.id = :usuarioId and b.diaSemana = :dia
              and b.horaInicio < :fin and b.horaFin > :inicio
              and b.id <> :idExcluir""")
    boolean haySolape(@Param("usuarioId") Long usuarioId, @Param("dia") DayOfWeek dia,
                      @Param("inicio") LocalTime inicio, @Param("fin") LocalTime fin,
                      @Param("idExcluir") Long idExcluir);

    boolean existsByUsuarioIdAndDiaSemanaAndHoraInicioAndHoraFin(
            Long usuarioId, DayOfWeek dia, LocalTime inicio, LocalTime fin);

    // bloques de varios usuarios de una sola vez (matchmaking: todos los tutores involucrados)
    List<BloqueHorario> findByUsuarioIdIn(java.util.Collection<Long> usuarioIds);
}
