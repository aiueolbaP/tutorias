package com.flores.tutorias.matchmaking;

import com.flores.tutorias.model.*;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

/** Pruebas del motor con objetos armados a mano: sin Spring ni base de datos. */
class MotorMatchmakingTest {

    // lunes 2 de marzo de 2026, 08:00
    static final LocalDateTime AHORA = LocalDateTime.of(2026, 3, 2, 8, 0);
    static final LocalDate MARTES = LocalDate.of(2026, 3, 3);
    static final LocalDate MIERCOLES = LocalDate.of(2026, 3, 4);

    static final Tag REDES = tag(1, "redes");
    static final Tag SQL = tag(2, "sql");
    static final Tag ARTE = tag(3, "arte");
    static final Tag MATE = tag(4, "matematicas");

    static final Materia CALCULO = materia(10, "Cálculo I", MATE);
    static final Materia BASES = materia(11, "Bases de Datos", SQL);
    static final Materia REDES_M = materia(12, "Redes", REDES);
    static final Materia PINTURA = materia(13, "Pintura", ARTE);

    // ---------- ayudas ----------

    static Tag tag(long id, String nombre) {
        Tag t = new Tag(); t.setId(id); t.setNombre(nombre); return t;
    }

    static Materia materia(long id, String nombre, Tag... tags) {
        Materia m = new Materia(); m.setId(id); m.setNombre(nombre);
        m.setTags(new HashSet<>(Arrays.asList(tags)));
        return m;
    }

    static Usuario usuario(long id) {
        Usuario u = new Usuario(); u.setId(id); u.setNombre("U" + id); return u;
    }

    static BloqueHorario clase(Usuario u, DayOfWeek dia, int ini, int fin, Materia m) {
        BloqueHorario b = new BloqueHorario();
        b.setUsuario(u); b.setDiaSemana(dia);
        b.setHoraInicio(LocalTime.of(ini, 0)); b.setHoraFin(LocalTime.of(fin, 0));
        b.setMateria(m);
        u.getBloques().add(b);
        return b;
    }

    /** Un estudiante que cursa Cálculo (clase el sábado temprano, para no estorbar a las pruebas). */
    static Usuario estudiante() {
        Usuario e = usuario(1);
        clase(e, DayOfWeek.SATURDAY, 8, 9, CALCULO);
        return e;
    }

    static Tutoria tutoria(long id, Materia m, Usuario tutor, LocalDate fecha, int ini, int fin, int cupo) {
        Tutoria t = new Tutoria();
        t.setId(id); t.setTitulo("T" + id); t.setMateria(m); t.setTutor(tutor);
        t.setFecha(fecha); t.setHoraInicio(LocalTime.of(ini, 0)); t.setHoraFin(LocalTime.of(fin, 0));
        t.setCupo(cupo);
        return t;
    }

    static Inscripcion inscripcion(Usuario e, Tutoria t) {
        Inscripcion i = new Inscripcion(); i.setEstudiante(e); i.setTutoria(t); return i;
    }

    static DatosMatch datos(Usuario est, Set<Long> tagsMis, Set<Long> tagsCarrera, List<Tutoria> candidatas,
                            Map<Long, Integer> inscritos, List<Inscripcion> mias) {
        Map<Long, List<BloqueHorario>> porTutor = new HashMap<>();
        for (Tutoria t : candidatas) {
            porTutor.put(t.getTutor().getId(), new ArrayList<>(t.getTutor().getBloques()));
        }
        return new DatosMatch(est, tagsMis, tagsCarrera, candidatas, porTutor, inscritos, mias, AHORA);
    }

    static DatosMatch datos(Usuario est, Tutoria... candidatas) {
        return datos(est, Set.of(MATE.getId()), Set.of(), List.of(candidatas), Map.of(), List.of());
    }

    static List<Long> ids(ResultadoMatch r) {
        return r.sugerencias().stream().map(s -> s.tutoria().getId()).toList();
    }

    // ---------- encaje horario ----------

    @Test
    void encajaEnLaHoraLibreDeAmbos() {
        Usuario est = estudiante(), tutor = usuario(2);
        clase(tutor, DayOfWeek.TUESDAY, 8, 10, BASES);                    // el tutor tiene clase 8-10
        clase(est, DayOfWeek.TUESDAY, 12, 14, BASES);                     // yo tengo clase 12-14
        Tutoria t = tutoria(100, CALCULO, tutor, MARTES, 10, 12, 5);

        ResultadoMatch r = MotorMatchmaking.sugerir(datos(est, t), ModoMatch.ESTRICTO, true);

        assertEquals(List.of(100L), ids(r));
        assertTrue(r.sugerencias().get(0).encaja());
        assertTrue(r.sugerencias().get(0).razones().stream().anyMatch(x -> x.contains("10:00 - 12:00")));
    }

    @Test
    void noEncajaPorMiClase_EstrictoDescarta_PriorizarPenaliza() {
        Usuario est = estudiante(), tutor = usuario(2);
        clase(est, DayOfWeek.TUESDAY, 10, 12, BASES);                     // yo tengo clase 10-12
        Tutoria t = tutoria(100, CALCULO, tutor, MARTES, 10, 11, 5);

        assertTrue(ids(MotorMatchmaking.sugerir(datos(est, t), ModoMatch.ESTRICTO, true)).isEmpty());

        Sugerencia s = MotorMatchmaking.sugerir(datos(est, t), ModoMatch.PRIORIZAR, true).sugerencias().get(0);
        assertFalse(s.encaja());
        // 50 (materia) + 19 (cercanía: 1 día) - 40
        assertEquals(50 + 19 - MotorMatchmaking.PENALIZACION_NO_ENCAJA, s.puntaje());
    }

    @Test
    void noEncajaPorLaClaseDelTutor() {
        Usuario est = estudiante(), tutor = usuario(2);
        clase(tutor, DayOfWeek.TUESDAY, 9, 11, BASES);                    // el tutor tiene clase 9-11
        Tutoria t = tutoria(100, CALCULO, tutor, MARTES, 10, 12, 5);

        assertTrue(ids(MotorMatchmaking.sugerir(datos(est, t), ModoMatch.ESTRICTO, true)).isEmpty());
        assertFalse(MotorMatchmaking.sugerir(datos(est, t), ModoMatch.PRIORIZAR, true).sugerencias().get(0).encaja());
    }

    @Test
    void tutoriaPegadaAUnaClaseCabe() {
        Usuario est = estudiante(), tutor = usuario(2);
        clase(est, DayOfWeek.TUESDAY, 8, 10, BASES);                      // termina a las 10
        clase(tutor, DayOfWeek.TUESDAY, 12, 14, BASES);                   // empieza a las 12
        Tutoria t = tutoria(100, CALCULO, tutor, MARTES, 10, 12, 5);      // justo en medio (intervalos semiabiertos)

        assertEquals(List.of(100L), ids(MotorMatchmaking.sugerir(datos(est, t), ModoMatch.ESTRICTO, true)));
    }

    @Test
    void estudianteSinHorarioEstaLibreTodaLaJornadaYSeAvisa() {
        Usuario est = usuario(1);                                         // sin clases, sin materias
        Usuario tutor = usuario(2);
        Tutoria t = tutoria(100, CALCULO, tutor, MARTES, 10, 12, 5);
        // sin materias: empieza en el nivel 3 (tags de la carrera)
        DatosMatch d = datos(est, Set.of(), Set.of(MATE.getId()), List.of(t), Map.of(), List.of());

        ResultadoMatch r = MotorMatchmaking.sugerir(d, ModoMatch.ESTRICTO, true);

        assertTrue(r.estudianteSinHorario());
        assertEquals(List.of(100L), ids(r));
        assertEquals(3, r.sugerencias().get(0).nivel());
    }

    @Test
    void tutorSinHorarioEstaLibreTodaLaJornada() {
        Usuario est = estudiante(), tutor = usuario(2);                   // el tutor no cargó clases
        Tutoria t = tutoria(100, CALCULO, tutor, MARTES, 7, 9, 5);

        assertEquals(List.of(100L), ids(MotorMatchmaking.sugerir(datos(est, t), ModoMatch.ESTRICTO, true)));
    }

    // ---------- filtros duros ----------

    @Test
    void sinCupoSeDescarta() {
        Usuario est = estudiante(), tutor = usuario(2);
        Tutoria llena = tutoria(100, CALCULO, tutor, MARTES, 10, 11, 2);
        Tutoria libre = tutoria(101, CALCULO, tutor, MARTES, 12, 13, 2);
        DatosMatch d = datos(est, Set.of(MATE.getId()), Set.of(), List.of(llena, libre),
                Map.of(100L, 2, 101L, 1), List.of());

        assertEquals(List.of(101L), ids(MotorMatchmaking.sugerir(d, ModoMatch.ESTRICTO, true)));
    }

    @Test
    void yaInscritoSeDescarta() {
        Usuario est = estudiante(), tutor = usuario(2);
        Tutoria t = tutoria(100, CALCULO, tutor, MARTES, 10, 11, 5);
        DatosMatch d = datos(est, Set.of(MATE.getId()), Set.of(), List.of(t), Map.of(),
                List.of(inscripcion(est, t)));

        assertTrue(ids(MotorMatchmaking.sugerir(d, ModoMatch.PRIORIZAR, true)).isEmpty());
    }

    @Test
    void yaEmpezoSeDescarta() {
        Usuario est = estudiante(), tutor = usuario(2);
        Tutoria hoyYaEmpezo = tutoria(100, CALCULO, tutor, AHORA.toLocalDate(), 7, 9, 5);   // hoy 07:00, ya pasó
        Tutoria hoyMasTarde = tutoria(101, CALCULO, tutor, AHORA.toLocalDate(), 15, 16, 5);

        assertEquals(List.of(101L), ids(MotorMatchmaking.sugerir(datos(est, hoyYaEmpezo, hoyMasTarde),
                ModoMatch.ESTRICTO, true)));
    }

    @Test
    void solapeConUnaInscripcionDeEsaMismaFechaSeDescarta_PeroNoDeOtraFecha() {
        Usuario est = estudiante(), tutor = usuario(2), otro = usuario(3);
        Tutoria inscrita = tutoria(200, BASES, otro, MARTES, 10, 12, 5);
        Tutoria choca = tutoria(100, CALCULO, tutor, MARTES, 11, 13, 5);
        Tutoria mismaHoraOtroDia = tutoria(101, CALCULO, tutor, MIERCOLES, 11, 13, 5);
        DatosMatch d = datos(est, Set.of(MATE.getId()), Set.of(), List.of(choca, mismaHoraOtroDia), Map.of(),
                List.of(inscripcion(est, inscrita)));

        assertEquals(List.of(101L), ids(MotorMatchmaking.sugerir(d, ModoMatch.PRIORIZAR, true)));
    }

    @Test
    void sinRelevanciaSeDescartaSalvoConVerTodas() {
        Usuario est = estudiante(), tutor = usuario(2);
        Tutoria pintura = tutoria(100, PINTURA, tutor, MARTES, 10, 11, 5);

        assertTrue(ids(MotorMatchmaking.sugerir(datos(est, pintura), ModoMatch.ESTRICTO, true)).isEmpty());
        assertEquals(List.of(100L), ids(MotorMatchmaking.sugerir(datos(est, pintura), ModoMatch.ESTRICTO, false)));
    }

    @Test
    void lasPropiasTutoriasDelEstudianteNoSonCandidatas() {
        Usuario est = estudiante();
        Tutoria propia = tutoria(100, CALCULO, est, MARTES, 10, 11, 5);

        assertTrue(ids(MotorMatchmaking.sugerir(datos(est, propia), ModoMatch.PRIORIZAR, false)).isEmpty());
    }

    // ---------- niveles, puntaje y orden ----------

    @Test
    void nivelesDeRelevanciaYPuntaje() {
        Usuario est = estudiante(), tutor = usuario(2);
        Tutoria nivel1 = tutoria(1, CALCULO, tutor, MARTES, 10, 11, 5);   // materia que cursa
        Tutoria nivel2 = tutoria(2, REDES_M, tutor, MARTES, 12, 13, 5);   // tag de mis materias (redes)
        Tutoria nivel3 = tutoria(3, BASES, tutor, MARTES, 14, 15, 5);     // tag de la carrera (sql)
        DatosMatch d = datos(est, Set.of(MATE.getId(), REDES.getId()), Set.of(SQL.getId(), MATE.getId()),
                List.of(nivel1, nivel2, nivel3), Map.of(), List.of());

        Map<Long, Sugerencia> por = new HashMap<>();
        MotorMatchmaking.sugerir(d, ModoMatch.ESTRICTO, true).sugerencias().forEach(s -> por.put(s.tutoria().getId(), s));

        assertEquals(1, por.get(1L).nivel());
        assertEquals(2, por.get(2L).nivel());
        assertEquals(3, por.get(3L).nivel());
        // nivel 1: 50 + 5 (tag matematicas en mi carrera) + 19
        assertEquals(50 + 5 + 19, por.get(1L).puntaje());
        // nivel 2: 10 (un tag de mis materias) + 19
        assertEquals(10 + 19, por.get(2L).puntaje());
        // nivel 3: 5 (un tag de la carrera) + 19
        assertEquals(5 + 19, por.get(3L).puntaje());
    }

    @Test
    void laCercaniaDeFechaSumaYNuncaEsNegativa() {
        Usuario est = estudiante(), tutor = usuario(2);
        Tutoria lejana = tutoria(100, CALCULO, tutor, AHORA.toLocalDate().plusDays(30), 10, 11, 5);

        assertEquals(50, MotorMatchmaking.sugerir(datos(est, lejana), ModoMatch.ESTRICTO, true)
                .sugerencias().get(0).puntaje());
    }

    @Test
    void ordenaPorPuntajeDescendente() {
        Usuario est = estudiante(), tutor = usuario(2);
        Tutoria soloTags = tutoria(1, REDES_M, tutor, MARTES, 10, 11, 5);
        Tutoria miMateria = tutoria(2, CALCULO, tutor, MARTES, 12, 13, 5);
        DatosMatch d = datos(est, Set.of(MATE.getId(), REDES.getId()), Set.of(), List.of(soloTags, miMateria),
                Map.of(), List.of());

        assertEquals(List.of(2L, 1L), ids(MotorMatchmaking.sugerir(d, ModoMatch.ESTRICTO, true)));
    }

    @Test
    void desempatesPorFechaHoraYCupos() {
        Usuario est = estudiante(), tutor = usuario(2);
        LocalDate lejos = AHORA.toLocalDate().plusDays(40);               // cercanía 0 para todas: mismo puntaje
        Tutoria tarde = tutoria(1, CALCULO, tutor, lejos, 15, 16, 5);
        Tutoria temprano = tutoria(2, CALCULO, tutor, lejos, 9, 10, 5);
        Tutoria otroDia = tutoria(3, CALCULO, tutor, lejos.minusDays(1), 18, 19, 5);
        Tutoria masCupos = tutoria(4, CALCULO, usuario(3), lejos, 9, 10, 9);   // misma hora que "temprano"

        List<Long> orden = ids(MotorMatchmaking.sugerir(datos(est, tarde, temprano, otroDia, masCupos),
                ModoMatch.ESTRICTO, true));

        // primero la fecha más cercana; el mismo día, la hora más temprana; a igual hora, más cupos libres
        assertEquals(List.of(3L, 4L, 2L, 1L), orden);
    }

    @Test
    void enModoPriorizarLasQueEncajanQuedanPorEncimaDeLasQueNo() {
        Usuario est = estudiante(), tutor = usuario(2);
        clase(est, DayOfWeek.TUESDAY, 10, 12, BASES);
        Tutoria noEncaja = tutoria(1, CALCULO, tutor, MARTES, 10, 11, 5);
        Tutoria encaja = tutoria(2, CALCULO, tutor, MARTES, 13, 14, 5);

        ResultadoMatch r = MotorMatchmaking.sugerir(datos(est, noEncaja, encaja), ModoMatch.PRIORIZAR, true);

        assertEquals(List.of(2L, 1L), ids(r));
    }

    @Test
    void sinCandidatasNoHayNada() {
        ResultadoMatch r = MotorMatchmaking.sugerir(datos(estudiante()), ModoMatch.ESTRICTO, true);
        assertTrue(r.sugerencias().isEmpty());
    }
}
