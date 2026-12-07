package com.flores.tutorias.controller;

import com.flores.tutorias.service.CatalogoService;
import com.flores.tutorias.service.UsuarioService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;

import java.security.Principal;

@Controller
@RequestMapping("/catalogo")
@RequiredArgsConstructor
public class CatalogoController {

    private final CatalogoService catalogoService;
    private final UsuarioService usuarioService;

    @GetMapping
    public String pagina(Principal principal, Model model) {
        model.addAttribute("tarjetas", catalogoService.tarjetas(usuarioService.idDe(principal.getName())));
        return "catalogo";
    }
}