package com.flores.tutorias.horario;

import org.junit.jupiter.api.Test;

import java.time.LocalTime;
import java.util.List;

import static com.flores.tutorias.horario.Intervalo.de;
import static org.junit.jupiter.api.Assertions.*;

class HorasLibresTest {

    // desde la hora dada hasta el cierre de la jornada (HorasLibres.CIERRE)
    private static Intervalo hasta(int horaInicio) {
        return new Intervalo(LocalTime.of(horaInicio, 0), HorasLibres.CIERRE);
    }


    // ---------- libres() ----------

    @Test
    void sinClasesTodaLaJornadaEstaLibre() {
        assertEquals(List.of(hasta(7)), HorasLibres.libres(List.of()));
    }

    @Test
    void ejemploDeLaDocumentacion() {
        // clases 08-10 y 12-14  =>  libres 07-08, 10-12, 14-21
        assertEquals(List.of(de(7, 8), de(10, 12), hasta(14)),
                HorasLibres.libres(List.of(de(8, 10), de(12, 14))));
    }

    @Test
    void bloquesDesordenadosDanElMismoResultado() {
        assertEquals(List.of(de(7, 8), de(10, 12), hasta(14)),
                HorasLibres.libres(List.of(de(12, 14), de(8, 10))));
    }

    @Test
    void bloqueQueEmpiezaALaApertura() {
        assertEquals(List.of(hasta(9)), HorasLibres.libres(List.of(de(7, 9))));
    }

    @Test
    void bloqueQueTerminaAlCierre() {
        assertEquals(List.of(de(7, 19)), HorasLibres.libres(List.of(hasta(19))));
    }

    @Test
    void bloquesPegadosNoDejanHuecoEntreSi() {
        assertEquals(List.of(de(7, 8), hasta(12)),
                HorasLibres.libres(List.of(de(8, 10), de(10, 12))));
    }

    @Test
    void bloquesSolapadosSeFusionan() {
        assertEquals(List.of(de(7, 8), hasta(13)),
                HorasLibres.libres(List.of(de(8, 11), de(10, 13))));
    }

    @Test
    void bloqueDentroDeOtroNoAfectaElResultado() {
        assertEquals(List.of(de(7, 8), hasta(14)),
                HorasLibres.libres(List.of(de(8, 14), de(9, 10))));
    }

    @Test
    void jornadaCompletaOcupadaNoDejaHorasLibres() {
        assertTrue(HorasLibres.libres(List.of(hasta(7))).isEmpty());
    }

    @Test
    void bloqueQueSobrepasaLaJornadaSeRecorta() {
        List<Intervalo> ocupados = List.of(
                new Intervalo(LocalTime.of(6, 0), LocalTime.of(8, 0)),
                new Intervalo(LocalTime.of(20, 0), LocalTime.of(22, 0)));
        assertEquals(List.of(de(8, 20)), HorasLibres.libres(ocupados));
    }

    // ---------- interseccion() ----------

    @Test
    void interseccionDeHorariosParcialmenteCompatibles() {
        List<Intervalo> estudiante = List.of(de(7, 10), hasta(12));
        List<Intervalo> tutor = List.of(de(9, 14), de(16, 18));
        assertEquals(List.of(de(9, 10), de(12, 14), de(16, 18)),
                HorasLibres.interseccion(estudiante, tutor));
    }

    @Test
    void interseccionVaciaSiNoCoinciden() {
        assertTrue(HorasLibres.interseccion(List.of(de(7, 9)), List.of(de(10, 12))).isEmpty());
    }

    @Test
    void intervalosQueSoloSeTocanNoSeIntersectan() {
        assertTrue(HorasLibres.interseccion(List.of(de(7, 9)), List.of(de(9, 12))).isEmpty());
    }

    @Test
    void interseccionConListaVacia() {
        assertTrue(HorasLibres.interseccion(List.of(), List.of(hasta(7))).isEmpty());
    }

    // ---------- cabe() ----------

    @Test
    void tutoriaDentroDeUnaHoraLibreCabe() {
        assertTrue(HorasLibres.cabe(List.of(de(10, 12), hasta(14)), de(15, 17)));
    }

    @Test
    void tutoriaExactaEnLaHoraLibreCabe() {
        assertTrue(HorasLibres.cabe(List.of(de(10, 12)), de(10, 12)));
    }

    @Test
    void tutoriaQueCruzaUnaClaseNoCabe() {
        // libres 10-12 y 14-21; una tutoría 11-15 atraviesa la clase de 12 a 14
        assertFalse(HorasLibres.cabe(List.of(de(10, 12), hasta(14)), de(11, 15)));
    }

    // ---------- Intervalo ----------

    @Test
    void intervaloInvalidoSeRechaza() {
        assertThrows(IllegalArgumentException.class, () -> de(10, 10));
        assertThrows(IllegalArgumentException.class, () -> de(12, 10));
    }

    @Test
    void etiquetaYMinutos() {
        assertEquals("07:00 - 08:30", new Intervalo(LocalTime.of(7, 0), LocalTime.of(8, 30)).etiqueta());
        assertEquals(90, new Intervalo(LocalTime.of(7, 0), LocalTime.of(8, 30)).minutos());
    }
}
