package com.flores.tutorias.repository;

import com.flores.tutorias.model.Tutoria;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface TutoriaRepository extends JpaRepository<Tutoria, Long> {

    boolean existsByMateriaId(Long materiaId);

    @Query("select t from Tutoria t join fetch t.materia join fetch t.tutor order by t.fecha, t.horaInicio")
    List<Tutoria> listar();

    // recibe un tutor id, verifica si tiene una tutoria en la misma hora, si hay choque tira true
    // la consulta busca todas las tutorias en la misma fecha y hora del tutor y tira true si hay
    // si es tutoria nueva, idexcluir pasa -1, para que no se compare consigo misma,

    @Query("""
            select count(t) > 0 from Tutoria t
            where t.tutor.id = :tutorId and t.fecha = :fecha
              and t.estado <> com.flores.tutorias.model.EstadoTutoria.CANCELADA
              and t.horaInicio < :fin and t.horaFin > :inicio
              and t.id <> :idExcluir""")
    boolean haySolape(@Param("tutorId") Long tutorId, @Param("fecha") LocalDate fecha,
                      @Param("inicio") LocalTime inicio, @Param("fin") LocalTime fin,
                      @Param("idExcluir") Long idExcluir);

    @Query("select t from Tutoria t join fetch t.materia where t.tutor.id = :tutorId order by t.fecha, t.horaInicio")
    List<Tutoria> listarDeTutor(@Param("tutorId") Long tutorId);

    Optional<Tutoria> findByIdAndTutorId(Long id, Long tutorId);

    // bloquea la fila hasta que termine la transacción: serializa las inscripciones de una misma tutoría
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select t from Tutoria t where t.id = :id")
    Optional<Tutoria> findByIdForUpdate(@Param("id") Long id);

    @Query("select t from Tutoria t join fetch t.materia m left join fetch m.tags join fetch t.tutor where t.id = :id")
    Optional<Tutoria> findConDetalle(@Param("id") Long id);

    // tutorías abiertas para inscripción, sin las propias del usuario, ahora saca tmb los tags para filtrar
    @Query("""
        select distinct t from Tutoria t
        join fetch t.materia m left join fetch m.tags join fetch t.tutor
        where t.estado = com.flores.tutorias.model.EstadoTutoria.PROGRAMADA
          and t.fecha >= :hoy and t.tutor.id <> :usuarioId
        order by t.fecha, t.horaInicio""")
    List<Tutoria> listarDisponibles(@Param("hoy") LocalDate hoy, @Param("usuarioId") Long usuarioId);

    boolean existsByTutorId(Long tutorId);

    // candidatas para el matchmaking: programadas dentro del horizonte de 21 dias, sin las propias del usuario
    //consigue tutorias con tags y materias sin mostrar las creadas de uno mismo
    @Query("""
            select distinct t from Tutoria t
            join fetch t.materia m left join fetch m.tags join fetch t.tutor
            where t.estado = com.flores.tutorias.model.EstadoTutoria.PROGRAMADA
              and t.fecha between :hoy and :hasta
              and t.tutor.id <> :usuarioId
            order by t.fecha, t.horaInicio""")
    List<Tutoria> candidatas(@Param("hoy") LocalDate hoy, @Param("hasta") LocalDate hasta,
                             @Param("usuarioId") Long usuarioId);

    // al desactivar un tutor, cancela sus tutorías futuras programadas en una sola sentencia
    // el flush vuelca cualquier cambio que este pendiente antes de que desactive el tutor
    // el clear limpia el cache para que no esten tutorias de un tutor que ya no está
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("""
            update Tutoria t set t.estado = com.flores.tutorias.model.EstadoTutoria.CANCELADA
            where t.tutor.id = :tutorId
              and t.estado = com.flores.tutorias.model.EstadoTutoria.PROGRAMADA
              and t.fecha >= :hoy""")
    int cancelarFuturasDeTutor(@Param("tutorId") Long tutorId, @Param("hoy") LocalDate hoy);
}
