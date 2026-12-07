package com.flores.tutorias.dto;

import com.flores.tutorias.model.Tutoria;

//muestra tutoria, cupo y si está inscrito o no
public record TarjetaTutoria(Tutoria tutoria, int inscritos, boolean inscrito) {

    public int disponibles() {
        return Math.max(0, tutoria.getCupo() - inscritos);
    }

    public boolean lleno() {
        return disponibles() == 0;
    }
}