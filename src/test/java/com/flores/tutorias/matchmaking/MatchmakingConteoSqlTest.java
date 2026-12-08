package com.flores.tutorias.matchmaking;

import com.flores.tutorias.PostgresTestConfig;
import com.flores.tutorias.model.*;
import com.flores.tutorias.repository.*;
import jakarta.persistence.EntityManagerFactory;
import org.hibernate.SessionFactory;
import org.hibernate.stat.Statistics;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Criterio de aceptación de rendimiento (spec sección 5 y 2.1):
 * con 50 tutorías de 10 tutores, el matchmaking debe ejecutarse en 8 sentencias SQL o menos.
 */
@SpringBootTest
@ActiveProfiles("test")
@Import(PostgresTestConfig.class)
class MatchmakingConteoSqlTest {

    @Autowired MatchmakingService matchmakingService;
    @Autowired EntityManagerFactory emf;
    @Autowired TagRepository tagRepo;
    @Autowired CarreraRepository carreraRepo;
    @Autowired MateriaRepository materiaRepo;
    @Autowired UsuarioRepository usuarioRepo;
    @Autowired BloqueHorarioRepository bloqueRepo;
    @Autowired TutoriaRepository tutoriaRepo;
    @Autowired InscripcionRepository inscripcionRepo;

    @Test
    void cincuentaTutoriasDeDiezTutoresEnOchoSentenciasOMenos() {
        Tag prog = new Tag(); prog.setNombre("prog-sql-test"); prog = tagRepo.save(prog);
        Tag bd = new Tag(); bd.setNombre("bd-sql-test"); bd = tagRepo.save(bd);

        Carrera sw = new Carrera();
        sw.setNombre("Software SQL Test");
        sw.setTags(Set.of(prog, bd));
        sw = carreraRepo.save(sw);

        Materia m1 = new Materia(); m1.setNombre("Estructuras SQL"); m1.setCarrera(sw); m1.setTags(Set.of(prog)); m1 = materiaRepo.save(m1);
        Materia m2 = new Materia(); m2.setNombre("Bases SQL"); m2.setCarrera(sw); m2.setTags(Set.of(bd)); m2 = materiaRepo.save(m2);

        Usuario est = new Usuario();
        est.setNombre("Estudiante SQL");
        est.setEmail("est-sql@udla.edu.ec");
        est.setPassword("hash");
        est.setRol(Rol.ESTUDIANTE);
        est.setCarrera(sw);
        est = usuarioRepo.save(est);

        BloqueHorario claseEst = new BloqueHorario();
        claseEst.setUsuario(est);
        claseEst.setDiaSemana(DayOfWeek.MONDAY);
        claseEst.setHoraInicio(LocalTime.of(8, 0));
        claseEst.setHoraFin(LocalTime.of(10, 0));
        claseEst.setMateria(m1);
        bloqueRepo.save(claseEst);

        // 10 tutores, cada uno con 2 bloques de clase y 5 tutorías = 50 tutorías en total
        LocalDate base = LocalDate.of(2026, 6, 15); // lunes
        List<Tutoria> creadas = new ArrayList<>();
        for (int i = 0; i < 10; i++) {
            Usuario tutor = new Usuario();
            tutor.setNombre("Tutor " + i);
            tutor.setEmail("tutor-sql-" + i + "@udla.edu.ec");
            tutor.setPassword("hash");
            tutor.setRol(Rol.TUTOR);
            tutor.setCarrera(sw);
            tutor = usuarioRepo.save(tutor);

            BloqueHorario bt1 = new BloqueHorario();
            bt1.setUsuario(tutor); bt1.setDiaSemana(DayOfWeek.TUESDAY);
            bt1.setHoraInicio(LocalTime.of(7, 0)); bt1.setHoraFin(LocalTime.of(9, 0));
            bt1.setMateria(m2);
            bloqueRepo.save(bt1);

            BloqueHorario bt2 = new BloqueHorario();
            bt2.setUsuario(tutor); bt2.setDiaSemana(DayOfWeek.WEDNESDAY);
            bt2.setHoraInicio(LocalTime.of(14, 0)); bt2.setHoraFin(LocalTime.of(16, 0));
            bt2.setMateria(m1);
            bloqueRepo.save(bt2);

            for (int j = 0; j < 5; j++) {
                Tutoria t = new Tutoria();
                t.setTitulo("Tutoría " + i + "-" + j);
                t.setMateria((i + j) % 2 == 0 ? m1 : m2);
                t.setTutor(tutor);
                t.setFecha(base.plusDays(1 + j));
                t.setHoraInicio(LocalTime.of(10 + (j % 3), 0));
                t.setHoraFin(LocalTime.of(11 + (j % 3), 0));
                t.setCupo(10);
                t.setEnlaceReunion("https://meet.google.com/sql-test-" + i + "-" + j);
                creadas.add(tutoriaRepo.save(t));
            }
        }

        // una inscripción previa para que también se pruebe esa consulta con datos reales
        Inscripcion ins = new Inscripcion();
        ins.setEstudiante(est);
        ins.setTutoria(creadas.get(0));
        ins.setFechaInscripcion(LocalDateTime.of(2026, 6, 15, 7, 0));
        inscripcionRepo.save(ins);

        Statistics stats = emf.unwrap(SessionFactory.class).getStatistics();
        stats.clear();

        ResultadoMatch resultado = matchmakingService.sugerir(
                est.getId(), ModoMatch.ESTRICTO, true, LocalDateTime.of(2026, 6, 15, 7, 30));

        long sentencias = stats.getPrepareStatementCount();
        assertFalse(resultado.sugerencias().isEmpty(), "Debería sugerir tutorías");
        assertTrue(sentencias <= 8,
                "Se esperaban 8 sentencias SQL o menos con 50 tutorías y 10 tutores, pero se ejecutaron " + sentencias);
    }
}
