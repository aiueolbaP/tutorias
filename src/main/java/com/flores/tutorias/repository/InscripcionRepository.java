package com.flores.tutorias.repository;

import com.flores.tutorias.model.Inscripcion;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;

public interface InscripcionRepository extends JpaRepository<Inscripcion, Long> {

    boolean existsByTutoriaIdAndEstudianteId(Long tutoriaId, Long estudianteId);

    long countByTutoriaId(Long tutoriaId);

    Optional<Inscripcion> findByTutoriaIdAndEstudianteId(Long tutoriaId, Long estudianteId);

    @Query("""
            select i from Inscripcion i join fetch i.tutoria t join fetch t.materia join fetch t.tutor
            where i.estudiante.id = :estudianteId order by t.fecha, t.horaInicio""")
    List<Inscripcion> listarDeEstudiante(@Param("estudianteId") Long estudianteId);

    // ids de las tutorías en las que ya está inscrito (para pintar las tarjetas)
    @Query("select i.tutoria.id from Inscripcion i where i.estudiante.id = :estudianteId")
    List<Long> idsTutoriasDe(@Param("estudianteId") Long estudianteId);

    // inscritos por tutoría, de una sola consulta: filas [idTutoria, cantidad]
    @Query("select i.tutoria.id, count(i) from Inscripcion i where i.tutoria.id in :ids group by i.tutoria.id")
    List<Object[]> contarPorTutorias(@Param("ids") Collection<Long> ids);

    // ¿ya tiene otra tutoría inscrita (no cancelada) que se solape ese día?
    @Query("""
            select count(i) > 0 from Inscripcion i
            where i.estudiante.id = :estudianteId and i.tutoria.fecha = :fecha
              and i.tutoria.estado = com.flores.tutorias.model.EstadoTutoria.PROGRAMADA
              and i.tutoria.horaInicio < :fin and i.tutoria.horaFin > :inicio""")
    boolean haySolape(@Param("estudianteId") Long estudianteId, @Param("fecha") LocalDate fecha,
                      @Param("inicio") LocalTime inicio, @Param("fin") LocalTime fin);

    void deleteByEstudianteId(Long estudianteId);

    // inscripciones activas del estudiante con su tutoría, materia y tutor (para el matchmaking)
    @Query("""
            select i from Inscripcion i
            join fetch i.tutoria t
            join fetch t.materia
            join fetch t.tutor
            where i.estudiante.id = :estudianteId
              and t.estado = com.flores.tutorias.model.EstadoTutoria.PROGRAMADA
              and t.fecha >= :hoy""")
    List<Inscripcion> activasDeEstudiante(@Param("estudianteId") Long estudianteId, @Param("hoy") LocalDate hoy);
}