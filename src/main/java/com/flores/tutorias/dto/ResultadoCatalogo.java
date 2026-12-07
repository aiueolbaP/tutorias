package com.flores.tutorias.dto;

import com.flores.tutorias.model.Materia;

import java.util.List;

//Lista de tutorias, si se está filtrando o no, y las materias del user
public record ResultadoCatalogo(List<TarjetaTutoria> tarjetas, boolean soloMisMaterias, List<Materia> misMaterias) {
}