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

//la idea es que con todos los datos no tenga que volver a consultar a los repositorios
//sino que resuelva en memoria todo
public final class MotorMatchmaking {

    // puntos para prioridad para la sugerencia
    //si yo tengo materia "a" y hay una materia "b" parecida y de otra carrera
    // es mejor recomendar una tutoria de una misma materia que cursa, a una que solo comparte tags la carrera
    // para tags hay un maximo, sino "b" podria tener mas puntaje que "a" xq comparte 6 tags y suma 60pts
    // quedando encima de una tutoria de mi materia "a" (50pts)
    public static final int PTS_MATERIA_QUE_CURSA = 50;
    public static final int PTS_POR_TAG_DE_MIS_MATERIAS = 10;
    public static final int MAX_TAGS_DE_MIS_MATERIAS = 30;
    public static final int PTS_POR_TAG_DE_CARRERA = 5;
    public static final int MAX_TAGS_DE_CARRERA = 15;
    public static final int PTS_CERCANIA_MAX = 20;

    //penalizacion por si no encaja en el horario, solo se usa en modo priorizar
    //el modo estricto descarta todas las que no encajan en el horario
    //priorizar si las muestra pero les quita puntaje para que no asomen tan arriba
    public static final int PENALIZACION_NO_ENCAJA = 40;

    private static final Locale ES = Locale.of("es", "EC");

    private MotorMatchmaking() {}

    //soloRelevantes true: se descartan las que no tienen relación con sus materias, tags ni carrera.
    //false ("ver todas"): no se filtra por relevancia.
    //modo es priorizar o estricto

    public static ResultadoMatch sugerir(DatosMatch d, ModoMatch modo, boolean soloRelevantes) {
        Usuario est = d.estudiante();

        // ---------- precálculo (una sola vez) ----------
        //del estudiante saca sus bloques, de cada bloque la materia, filtra los nulos y de las que quedan saca el id
        Set<Long> misMaterias = est.getBloques().stream()
                .map(BloqueHorario::getMateria).filter(Objects::nonNull)
                .map(Materia::getId).collect(Collectors.toSet());

        //saca horas libres por dia
        Map<DayOfWeek, List<Intervalo>> libresEstudiante = libresPorDia(est.getBloques());

        //de cada inscripcion saca la tutoria y saca su id, queda un listado de ids de las tutorias en las que se está inscrito
        Set<Long> inscritoEn = d.misInscripciones().stream()
                .map(i -> i.getTutoria().getId()).collect(Collectors.toSet());

        //de cada inscripcion saca la tutoria
        //mira que siga programada la tutoria y saca
        //fecha de inscripcion - intervalo(s) de tutoria(s)
        Map<LocalDate, List<Intervalo>> misInscripcionesPorFecha = new HashMap<>();
        for (Inscripcion i : d.misInscripciones()) {
            Tutoria t = i.getTutoria();
            if (t.getEstado() == EstadoTutoria.PROGRAMADA) {
                misInscripcionesPorFecha.computeIfAbsent(t.getFecha(), f -> new ArrayList<>())
                        .add(new Intervalo(t.getHoraInicio(), t.getHoraFin()));
            }
        }

        // horas libres de cada tutor: se calculan la primera vez que se necesitan (aparece mas despues)
        // es un json anidado de
        // idTutor : { diaSemana : Intervalos libres}
        Map<Long, Map<DayOfWeek, List<Intervalo>>> libresTutor = new HashMap<>();

        //listado de las sugerencias de tutorias, vacio al principio
        //el for lo que hará es aplicar filtros sobre cada tutoria, cada filtro que cumpla la descarta
        List<Sugerencia> resultado = new ArrayList<>();

        //ojo q candidatas son basicamente todas las tutorias menos las propias
        for (Tutoria t : d.candidatas()) {
            Long tutorId = t.getTutor().getId();

            // ---------- filtros duros, en orden: se detiene en el primero que falle ----------

            // por el continue, ni bien cumpla algun filtro, se salta esa tutoria
            // si no está "programada" o si es propia, chao
            if (t.getEstado() != EstadoTutoria.PROGRAMADA || tutorId.equals(est.getId())) continue;
            // si ya se está inscrito chao
            if (inscritoEn.contains(t.getId())) continue;                                  // 1. ya inscrito
            //inscritosPorTutoria era un json de idTutoria : numInscritos, busca como clave el id de la tutoria
            //actual, si no tiene manda 0
            int inscritos = d.inscritosPorTutoria().getOrDefault(t.getId(), 0);
            // con inscritos calcula el cupo que queda, si no hay chao
            if (t.getCupo() - inscritos <= 0) continue;
            // si la hora inicio es antes que la actual (ya empezó), chau
            if (!LocalDateTime.of(t.getFecha(), t.getHoraInicio()).isAfter(d.ahora())) continue;

            Intervalo franja = new Intervalo(t.getHoraInicio(), t.getHoraFin());
            //misInscripciones es un json de fecha : [intervalo1, intervalo2, etc]
            //consigue por fecha el listado de intervalos y mira si alguno choca con el actual
            //si choca, chao
            if (misInscripcionesPorFecha.getOrDefault(t.getFecha(), List.of()).stream()
                    .anyMatch(franja::seSolapaCon)) continue;

            // de la tutoria saca la materia - tags - idTags
            Set<Long> tagsTutoria = t.getMateria().getTags().stream().map(Tag::getId).collect(Collectors.toSet());

            //aja
            boolean esMiMateria = misMaterias.contains(t.getMateria().getId());

            // filtra el tagsMisMaterias para ver si la tutoria tiene alguno de ellos, cuenta cuantos hay
            long enComunConMisMaterias = tagsTutoria.stream().filter(d.tagsMisMaterias()::contains).count();

            // lo mismo pero con la carrera
            /** Por cierto, el :: sirve como un mini lambda
             * en vez de hacer un
             * filter(tag -> d.tagsCarrera().contains(tag)) para aplicar la funcion sobre cada tag de tagsTutoria
             * mejor solo hace filter(d.tagsCarrera()::contains)
             * */
            long enComunConCarrera = tagsTutoria.stream().filter(d.tagsCarrera()::contains).count();

            //aca es la prioridad, si es directamente de mi materia - 1 (alto)
            //si tiene tags en comun con mis materias - 2
            //y si tiene tags en comun con mi carrera - 3 (el mas bajo)
            int nivel = esMiMateria ? 1 : enComunConMisMaterias > 0 ? 2 : enComunConCarrera > 0 ? 3 : 0;
            //si se busca solo relevantes y la tutoria queda con 0, chau
            if (soloRelevantes && nivel == 0) continue;

            // 5. encaje horario: intersección de mis horas libres de ese día con las del tutor
            DayOfWeek dia = t.getFecha().getDayOfWeek();
            // se vuelve a comprobar contra las clases del tutor aunque al publicar ya se validó
            // él pudo agregar clases después
            List<Intervalo> libresDelTutor = libresTutor
                    //libres tutor era un anidado de idTutor : {diaSemana : Intervalos}
                    //settea el tutorId como key y con el mismo id calcular las horas libres de ese tutor
                    .computeIfAbsent(tutorId, id -> libresPorDia(d.bloquesPorTutor().getOrDefault(id, List.of())))
                    .get(dia);
            //busca la interseccion de las horas libres de ambos
            List<Intervalo> deAmbos = HorasLibres.interseccion(libresEstudiante.get(dia), libresDelTutor);
            //a ver si encaja la tutoria en las horas libres de ambos
            boolean encaja = HorasLibres.cabe(deAmbos, franja);

            //si no encaja y se buscan solo las que encajen chao
            if (!encaja && modo == ModoMatch.ESTRICTO) continue;

            // ---------- puntaje ----------
            int puntaje = 0;
            if (esMiMateria) {
                puntaje += PTS_MATERIA_QUE_CURSA;
            } else {
                //si no es de la materia, agarra el minimo entre el max por tags o el total de puntos por tags
                puntaje += (int) Math.min(MAX_TAGS_DE_MIS_MATERIAS, enComunConMisMaterias * PTS_POR_TAG_DE_MIS_MATERIAS);
            }
            //agarra el minimo entre el max por tags de carrera, o el total de puntos por tags de carrera
            puntaje += (int) Math.min(MAX_TAGS_DE_CARRERA, enComunConCarrera * PTS_POR_TAG_DE_CARRERA);

            //suma puntos en base a cuanto falta para la tutoria, mientras mas cerca este la fecha, mas puntos tiene
            long dias = ChronoUnit.DAYS.between(d.ahora().toLocalDate(), t.getFecha());
            puntaje += (int) Math.max(0, PTS_CERCANIA_MAX - dias);

            //penalizacion
            if (!encaja) puntaje -= PENALIZACION_NO_ENCAJA;

            //añade la sugerencia con la tutoria, numInscritos, el puntaje, si encaja o no, el nivel de prioridad y listado de razones
            //razones necesita un monton de las cosas calculadas para generar
            resultado.add(new Sugerencia(t, inscritos, puntaje, encaja, nivel,
                    razones(t, esMiMateria, d, enComunConMisMaterias, enComunConCarrera, encaja, deAmbos,
                            franja, dia, t.getCupo() - inscritos, dias)));
        }

        // para desempatar, ordena primero por puntaje, despues por fecha, por horadeInicio y por cupos
        resultado.sort(Comparator.comparingInt(Sugerencia::puntaje).reversed()
                .thenComparing(s -> s.tutoria().getFecha())
                .thenComparing(s -> s.tutoria().getHoraInicio())
                .thenComparing(Comparator.comparingInt(
                        (Sugerencia s) -> s.tutoria().getCupo() - s.inscritos()).reversed()));

        //devuelve el listado de sugerencias y si el estudiante tiene horario o no
        return new ResultadoMatch(resultado, est.getBloques().isEmpty());
    }

    // ---------- horas libres ----------

    /** Horas libres de cada día de la semana (un día sin clases queda libre toda la jornada). */

    /** por contexto, computeIfAbsent es para los diccionarios, si una clave no tiene valor, le calcula uno nuevo
     * en base a la funcion que se le pase*/
    static Map<DayOfWeek, List<Intervalo>> libresPorDia(Collection<BloqueHorario> bloques) {
        Map<DayOfWeek, List<Intervalo>> ocupados = new EnumMap<>(DayOfWeek.class);
        for (BloqueHorario b : bloques) {
            //por cada bloque, saca su dia como clave y, si no tiene valor, le asigna un array con los intervalos
            //en los que hay clases
            ocupados.computeIfAbsent(b.getDiaSemana(), x -> new ArrayList<>())
                    .add(new Intervalo(b.getHoraInicio(), b.getHoraFin()));
        }

        //por cada dia en la lista de dias de la semana nativa de java xd (DayOfWeek.values())
        //o sea por cada dia de la semana le aplica la funcion de horas libres
        //ese HorasLibres,libres() tmb ya está comentado
        Map<DayOfWeek, List<Intervalo>> libres = new EnumMap<>(DayOfWeek.class);
        for (DayOfWeek dia : DayOfWeek.values()) {
            libres.put(dia, HorasLibres.libres(ocupados.getOrDefault(dia, List.of())));
        }
        return libres;
    }

    // ---------- razones ----------
    // con todos los datos cargados o calculados, crea una lista de razones por las que aparece una sugerencia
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
