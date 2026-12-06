package com.flores.tutorias.repository;

import com.flores.tutorias.model.BloqueHorario;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.DayOfWeek;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

public interface BloqueHorarioRepository extends JpaRepository<BloqueHorario, Long> {

    List<BloqueHorario> findByUsuarioId(Long usuarioId);

    // siempre se busca por id Y dueño: un usuario no puede tocar bloques ajenos
    Optional<BloqueHorario> findByIdAndUsuarioId(Long id, Long usuarioId);

    // idExcluir = -1 para un bloque nuevo (evita parámetros null en PostgreSQL)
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
}
