package com.flores.tutorias.dto;

import java.util.Set;

//un record para no tener que meter las logicas de getter y demas, ademas asegura que no cambie xq sus atributos son
//private final
public record FiltroCatalogo(String q, Set<Long> tagIds, boolean todas) {
}