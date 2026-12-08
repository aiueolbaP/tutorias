package com.flores.tutorias.matchmaking;

import com.flores.tutorias.horario.HorasLibres;
import com.flores.tutorias.horario.Intervalo;
import com.flores.tutorias.model.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Motor de matchmaking: recibe entidades ya cargadas y devuelve las sugerencias ordenadas.
 * No usa repositorios (el requisito de rendimiento de la spec: se resuelve en memoria).
 * Las comparaciones de materias y tags se hacen por id, no por identidad de objetos.
 */
public final class MotorMatchmaking {

    // ---- pesos del puntaje (fáciles de ajustar) ----
    public static final int PTS_MATERIA_QUE_CURSA = 50;
    public static final int PTS_POR_TAG_DE_MIS_MATERIAS = 10;
    public static final int MAX_TAGS_DE_MIS_MATERIAS = 30;
    public static final int PTS_POR_TAG_DE_CARRERA = 5;
    public static final int MAX_TAGS_DE_CARRERA = 15;
    public static final int PTS_CERCANIA_MAX = 20;
    /** Puntos que pierde una tutoría que no encaja (solo en modo PRIORIZAR). */
    public static final int PENALIZACION_NO_ENCAJA = 40;

    private static final Locale ES = Locale.of("es", "EC");

    private MotorMatchmaking() {}

    /**
     * @param soloRelevantes true: se descartan las que no tienen relación con sus materias, tags ni carrera.
     *                       false ("ver todas"): no se filtra por relevancia.
     */
    public static ResultadoMatch sugerir(DatosMatch d, ModoMatch modo, boolean soloRelevantes) {
        Usuario est = d.estudiante();

        // ---------- precálculo (una sola vez) ----------
        Set<Long> misMaterias = est.getBloques().stream()
                .map(BloqueHorario::getMateria).filter(Objects::nonNull)
                .map(Materia::getId).collect(Collectors.toSet());
        Map<DayOfWeek, List<Intervalo>> libresEstudiante = libresPorDia(est.getBloques());
        Set<Long> inscritoEn = d.misInscripciones().stream()
                .map(i -> i.getTutoria().getId()).collect(Collectors.toSet());
        Map<LocalDate, List<Intervalo>> misInscripcionesPorFecha = new HashMap<>();
        for (Inscripcion i : d.misInscripciones()) {
            Tutoria t = i.getTutoria();
            if (t.getEstado() == EstadoTutoria.PROGRAMADA) {
                misInscripcionesPorFecha.computeIfAbsent(t.getFecha(), f -> new ArrayList<>())
                        .add(new Intervalo(t.getHoraInicio(), t.getHoraFin()));
            }
        }
        // horas libres de cada tutor: se calculan la primera vez que se necesitan
        Map<Long, Map<DayOfWeek, List<Intervalo>>> libresTutor = new HashMap<>();

        List<Sugerencia> resultado = new ArrayList<>();
        for (Tutoria t : d.candidatas()) {
            Long tutorId = t.getTutor().getId();

            // ---------- filtros duros, en orden: se detiene en el primero que falle ----------
            if (t.getEstado() != EstadoTutoria.PROGRAMADA || tutorId.equals(est.getId())) continue;
            if (inscritoEn.contains(t.getId())) continue;                                  // 1. ya inscrito
            int inscritos = d.inscritosPorTutoria().getOrDefault(t.getId(), 0);
            if (t.getCupo() - inscritos <= 0) continue;                                    // 2. sin cupo
            if (!LocalDateTime.of(t.getFecha(), t.getHoraInicio()).isAfter(d.ahora())) continue; // 3. ya empezó

            Intervalo franja = new Intervalo(t.getHoraInicio(), t.getHoraFin());
            // 4. se solapa con una tutoría en la que ya me inscribí esa misma fecha
            //    (mis clases se repiten cada semana, pero las inscripciones son de una fecha concreta)
            if (misInscripcionesPorFecha.getOrDefault(t.getFecha(), List.of()).stream()
                    .anyMatch(franja::seSolapaCon)) continue;

            // relevancia (por ids)
            Set<Long> tagsTutoria = t.getMateria().getTags().stream().map(Tag::getId).collect(Collectors.toSet());
            boolean esMiMateria = misMaterias.contains(t.getMateria().getId());
            long enComunConMisMaterias = tagsTutoria.stream().filter(d.tagsMisMaterias()::contains).count();
            long enComunConCarrera = tagsTutoria.stream().filter(d.tagsCarrera()::contains).count();
            int nivel = esMiMateria ? 1 : enComunConMisMaterias > 0 ? 2 : enComunConCarrera > 0 ? 3 : 0;
            if (soloRelevantes && nivel == 0) continue;

            // 5. encaje horario: intersección de mis horas libres de ese día con las del tutor
            DayOfWeek dia = t.getFecha().getDayOfWeek();
            // se vuelve a comprobar contra las clases del tutor aunque al publicar ya se validó:
            // él pudo agregar clases después
            List<Intervalo> libresDelTutor = libresTutor
                    .computeIfAbsent(tutorId, id -> libresPorDia(d.bloquesPorTutor().getOrDefault(id, List.of())))
                    .get(dia);
            List<Intervalo> deAmbos = HorasLibres.interseccion(libresEstudiante.get(dia), libresDelTutor);
            boolean encaja = HorasLibres.cabe(deAmbos, franja);
            if (!encaja && modo == ModoMatch.ESTRICTO) continue;

            // ---------- puntaje ----------
            int puntaje = 0;
            if (esMiMateria) {
                puntaje += PTS_MATERIA_QUE_CURSA;
            } else {
                puntaje += (int) Math.min(MAX_TAGS_DE_MIS_MATERIAS, enComunConMisMaterias * PTS_POR_TAG_DE_MIS_MATERIAS);
            }
            puntaje += (int) Math.min(MAX_TAGS_DE_CARRERA, enComunConCarrera * PTS_POR_TAG_DE_CARRERA);
            long dias = ChronoUnit.DAYS.between(d.ahora().toLocalDate(), t.getFecha());
            puntaje += (int) Math.max(0, PTS_CERCANIA_MAX - dias);
            if (!encaja) puntaje -= PENALIZACION_NO_ENCAJA;

            resultado.add(new Sugerencia(t, inscritos, puntaje, encaja, nivel,
                    razones(t, esMiMateria, d, enComunConMisMaterias, enComunConCarrera, encaja, deAmbos,
                            franja, dia, t.getCupo() - inscritos, dias)));
        }

        // desempates: fecha, hora de inicio y más cupos libres
        resultado.sort(Comparator.comparingInt(Sugerencia::puntaje).reversed()
                .thenComparing(s -> s.tutoria().getFecha())
                .thenComparing(s -> s.tutoria().getHoraInicio())
                .thenComparing(Comparator.comparingInt(
                        (Sugerencia s) -> s.tutoria().getCupo() - s.inscritos()).reversed()));

        return new ResultadoMatch(resultado, est.getBloques().isEmpty());
    }

    // ---------- horas libres ----------

    /** Horas libres de cada día de la semana (un día sin clases queda libre toda la jornada). */
    static Map<DayOfWeek, List<Intervalo>> libresPorDia(Collection<BloqueHorario> bloques) {
        Map<DayOfWeek, List<Intervalo>> ocupados = new EnumMap<>(DayOfWeek.class);
        for (BloqueHorario b : bloques) {
            ocupados.computeIfAbsent(b.getDiaSemana(), x -> new ArrayList<>())
                    .add(new Intervalo(b.getHoraInicio(), b.getHoraFin()));
        }
        Map<DayOfWeek, List<Intervalo>> libres = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek dia : DayOfWeek.values()) {
            libres.put(dia, HorasLibres.libres(ocupados.getOrDefault(dia, List.of())));
        }
        return libres;
    }

    // ---------- razones ----------

    private static List<String> razones(Tutoria t, boolean esMiMateria, DatosMatch d, long conMaterias,
                                        long conCarrera, boolean encaja, List<Intervalo> deAmbos,
                                        Intervalo franja, DayOfWeek dia, int cupos, long dias) {
        List<String> r = new ArrayList<>();
        if (esMiMateria) {
            r.add("Es de tu materia " + t.getMateria().getNombre());
        }
        if (!esMiMateria && conMaterias > 0) {
            r.add("Comparte tags con tus materias: " + nombresDeTags(t, d.tagsMisMaterias()));
        }
        if (conCarrera > 0) {
            r.add("Relacionada con tu carrera: " + nombresDeTags(t, d.tagsCarrera()));
        }
        String nombreDia = dia.getDisplayName(TextStyle.FULL, ES);
        if (encaja) {
            Intervalo hueco = deAmbos.stream().filter(l -> l.contiene(franja)).findFirst().orElse(franja);
            r.add("Cabe en las horas libres de ambos: " + nombreDia + " " + hueco.etiqueta());
        } else {
            r.add("No cabe del todo en las horas libres de ambos (" + nombreDia + ")");
        }
        r.add(cupos == 1 ? "Queda 1 cupo" : "Quedan " + cupos + " cupos");
        r.add(dias == 0 ? "Es hoy" : dias == 1 ? "Es mañana" : "Es en " + dias + " días");
        return r;
    }

    private static String nombresDeTags(Tutoria t, Set<Long> ids) {
        return t.getMateria().getTags().stream()
                .filter(tag -> ids.contains(tag.getId()))
                .map(Tag::getNombre).sorted().collect(Collectors.joining(", "));
    }
}
