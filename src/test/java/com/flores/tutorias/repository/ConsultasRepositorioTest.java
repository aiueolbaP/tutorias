package com.flores.tutorias.repository;

import com.flores.tutorias.PostgresTestConfig;
import com.flores.tutorias.model.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.ActiveProfiles;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas de consultas JPQL contra PostgreSQL real (Testcontainers, no H2). */
@DataJpaTest
@ActiveProfiles("test")
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
@Import(PostgresTestConfig.class)
class ConsultasRepositorioTest {

    @Autowired TagRepository tagRepo;
    @Autowired CarreraRepository carreraRepo;
    @Autowired MateriaRepository materiaRepo;
    @Autowired UsuarioRepository usuarioRepo;
    @Autowired BloqueHorarioRepository bloqueRepo;
    @Autowired TutoriaRepository tutoriaRepo;

    private Tag tag(String nombre) {
        Tag t = new Tag();
        t.setNombre(nombre);
        return tagRepo.save(t);
    }

    private Carrera carrera(String nombre, Tag... tags) {
        Carrera c = new Carrera();
        c.setNombre(nombre);
        c.setTags(Set.of(tags));
        return carreraRepo.save(c);
    }

    private Materia materia(String nombre, Carrera carrera, Tag... tags) {
        Materia m = new Materia();
        m.setNombre(nombre);
        m.setCarrera(carrera);
        m.setTags(Set.of(tags));
        return materiaRepo.save(m);
    }

    private Usuario usuario(String email, Rol rol, Carrera carrera) {
        Usuario u = new Usuario();
        u.setNombre(email);
        u.setEmail(email);
        u.setPassword("hash");
        u.setRol(rol);
        u.setCarrera(carrera);
        return usuarioRepo.save(u);
    }

    private Tutoria tutoria(String titulo, Materia m, Usuario tutor, LocalDate fecha, int ini, int fin, EstadoTutoria estado) {
        Tutoria t = new Tutoria();
        t.setTitulo(titulo);
        t.setMateria(m);
        t.setTutor(tutor);
        t.setFecha(fecha);
        t.setHoraInicio(LocalTime.of(ini, 0));
        t.setHoraFin(LocalTime.of(fin, 0));
        t.setCupo(5);
        t.setEnlaceReunion("https://meet.google.com/abc-defg-hij");
        t.setEstado(estado);
        return tutoriaRepo.save(t);
    }

    @Test
    void haySolapeEnBloqueHorario_IntervalosQueSeTocanNoSeSolapan() {
        Carrera sw = carrera("Software");
        Usuario est = usuario("est1@udla.edu.ec", Rol.ESTUDIANTE, sw);

        BloqueHorario b = new BloqueHorario();
        b.setUsuario(est);
        b.setDiaSemana(DayOfWeek.MONDAY);
        b.setHoraInicio(LocalTime.of(10, 0));
        b.setHoraFin(LocalTime.of(12, 0));
        bloqueRepo.save(b);

        // pegados por izquierda (08-10) o derecha (12-14): NO se solapan
        assertFalse(bloqueRepo.haySolape(est.getId(), DayOfWeek.MONDAY, LocalTime.of(8, 0), LocalTime.of(10, 0), -1L));
        assertFalse(bloqueRepo.haySolape(est.getId(), DayOfWeek.MONDAY, LocalTime.of(12, 0), LocalTime.of(14, 0), -1L));

        // solape parcial (11-13) o contenido (10:30-11:30): SÍ se solapan
        assertTrue(bloqueRepo.haySolape(est.getId(), DayOfWeek.MONDAY, LocalTime.of(11, 0), LocalTime.of(13, 0), -1L));
        assertTrue(bloqueRepo.haySolape(est.getId(), DayOfWeek.MONDAY, LocalTime.of(10, 30), LocalTime.of(11, 30), -1L));

        // excluyendo el propio id al editar: NO se solapa consigo mismo
        assertFalse(bloqueRepo.haySolape(est.getId(), DayOfWeek.MONDAY, LocalTime.of(10, 0), LocalTime.of(12, 0), b.getId()));
    }

    @Test
    void haySolapeEnTutoria_IntervalosQueSeTocanNoSeSolapanYCanceladasNoCuentan() {
        Carrera sw = carrera("Software2");
        Materia m = materia("Algoritmos", sw);
        Usuario tutor = usuario("tutor1@udla.edu.ec", Rol.TUTOR, sw);
        LocalDate fecha = LocalDate.of(2026, 6, 10);

        Tutoria activa = tutoria("T1", m, tutor, fecha, 10, 12, EstadoTutoria.PROGRAMADA);
        tutoria("T2-cancelada", m, tutor, fecha, 14, 16, EstadoTutoria.CANCELADA);

        assertFalse(tutoriaRepo.haySolape(tutor.getId(), fecha, LocalTime.of(8, 0), LocalTime.of(10, 0), -1L));
        assertFalse(tutoriaRepo.haySolape(tutor.getId(), fecha, LocalTime.of(12, 0), LocalTime.of(14, 0), -1L));
        assertTrue(tutoriaRepo.haySolape(tutor.getId(), fecha, LocalTime.of(11, 0), LocalTime.of(13, 0), -1L));
        assertFalse(tutoriaRepo.haySolape(tutor.getId(), fecha, LocalTime.of(10, 0), LocalTime.of(12, 0), activa.getId()));
        // la cancelada de 14-16 no bloquea una nueva tutoría en esa franja
        assertFalse(tutoriaRepo.haySolape(tutor.getId(), fecha, LocalTime.of(14, 0), LocalTime.of(16, 0), -1L));
    }

    @Test
    void porCarreraDevuelvePropiasYLasQueCompartenTag() {
        Tag prog = tag("programacion");
        Tag arte = tag("arte");
        Carrera sw = carrera("Ing. Software", prog);
        Carrera diseno = carrera("Diseño", arte);

        Materia propia = materia("POO", sw);
        Materia compartida = materia("Diseño Web", diseno, prog); // otra carrera, pero comparte tag "programacion"
        materia("Escultura", diseno, arte);                        // otra carrera y otro tag

        List<String> nombres = materiaRepo.porCarrera(sw.getId()).stream().map(Materia::getNombre).toList();
        assertEquals(List.of("Diseño Web", "POO"), nombres);
    }

    @Test
    void listarDisponiblesFiltraCanceladasPasadasYPropias() {
        Tag t1 = tag("java");
        Carrera sw = carrera("Software3", t1);
        Materia m = materia("Java", sw, t1);
        Usuario yo = usuario("yo@udla.edu.ec", Rol.TUTOR, sw);
        Usuario otro = usuario("otro@udla.edu.ec", Rol.TUTOR, sw);
        LocalDate hoy = LocalDate.of(2026, 6, 10);

        Tutoria ok = tutoria("Disponible", m, otro, hoy.plusDays(1), 10, 12, EstadoTutoria.PROGRAMADA);
        tutoria("Pasada", m, otro, hoy.minusDays(1), 10, 12, EstadoTutoria.PROGRAMADA);
        tutoria("Cancelada", m, otro, hoy.plusDays(1), 14, 16, EstadoTutoria.CANCELADA);
        tutoria("Propia", m, yo, hoy.plusDays(1), 16, 18, EstadoTutoria.PROGRAMADA);

        List<Tutoria> disponibles = tutoriaRepo.listarDisponibles(hoy, yo.getId());
        assertEquals(1, disponibles.size());
        assertEquals(ok.getId(), disponibles.get(0).getId());
    }

    @Test
    void cancelarFuturasDeTutorCancelaSoloLasProgramadasDesdeHoy() {
        Carrera sw = carrera("Software4");
        Materia m = materia("Sistemas", sw);
        Usuario tutor = usuario("tutor-desact@udla.edu.ec", Rol.TUTOR, sw);
        Usuario otro = usuario("otro-tutor@udla.edu.ec", Rol.TUTOR, sw);
        LocalDate hoy = LocalDate.of(2026, 6, 10);

        Tutoria pasada = tutoria("Pasada", m, tutor, hoy.minusDays(1), 10, 12, EstadoTutoria.PROGRAMADA);
        Tutoria futura = tutoria("Futura", m, tutor, hoy.plusDays(2), 10, 12, EstadoTutoria.PROGRAMADA);
        Tutoria deOtro = tutoria("De otro", m, otro, hoy.plusDays(2), 14, 16, EstadoTutoria.PROGRAMADA);

        int afectadas = tutoriaRepo.cancelarFuturasDeTutor(tutor.getId(), hoy);

        assertEquals(1, afectadas);
        assertEquals(EstadoTutoria.PROGRAMADA, tutoriaRepo.findById(pasada.getId()).orElseThrow().getEstado());
        assertEquals(EstadoTutoria.CANCELADA, tutoriaRepo.findById(futura.getId()).orElseThrow().getEstado());
        assertEquals(EstadoTutoria.PROGRAMADA, tutoriaRepo.findById(deOtro.getId()).orElseThrow().getEstado());
    }
}
