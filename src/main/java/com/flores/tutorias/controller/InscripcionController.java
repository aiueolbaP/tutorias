package com.flores.tutorias.controller;

import com.flores.tutorias.service.CatalogoService;
import com.flores.tutorias.service.InscripcionService;
import com.flores.tutorias.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/** Siempre opera sobre el usuario logueado: la URL solo lleva el id de la tutoría. */
@Controller
@RequestMapping("/inscripciones")
@RequiredArgsConstructor
public class InscripcionController {

    private final InscripcionService service;
    private final CatalogoService catalogoService;
    private final UsuarioService usuarioService;

    @GetMapping
    public String pagina(Principal principal, Model model) {
        model.addAttribute("inscripciones", service.listar(usuarioService.idDe(principal.getName())));
        return "inscripciones";
    }

    // devuelve la tarjeta actualizada si se pudo, si no manda tmb el mensaje de rechazo
    @PostMapping("/{tutoriaId}")
    public String inscribir(@PathVariable Long tutoriaId, Principal principal, Model model) {
        Long uid = usuarioService.idDe(principal.getName());
        String error = service.inscribir(tutoriaId, uid);
        if (error != null) model.addAttribute("error", error);
        model.addAttribute("t", catalogoService.tarjeta(tutoriaId, uid));
        return "fragments/tarjeta :: tarjeta";
    }

    @DeleteMapping("/{tutoriaId}")
    public String cancelar(@PathVariable Long tutoriaId, Principal principal, Model model) {
        Long uid = usuarioService.idDe(principal.getName());
        String error = service.cancelar(tutoriaId, uid);
        if (error != null) model.addAttribute("error", error);
        model.addAttribute("inscripciones", service.listar(uid));
        return "inscripciones :: lista";
    }
}