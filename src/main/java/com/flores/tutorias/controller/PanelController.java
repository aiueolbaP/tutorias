package com.flores.tutorias.controller;

import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
public class PanelController {

    @GetMapping("/admin/panel")
    public String admin(Model model) {
        model.addAttribute("titulo", "Panel de Administrador");
        model.addAttribute("esAdmin", true);
        return "panel";
    }

    @GetMapping("/tutor/panel")
    public String tutor(Model model) {
        model.addAttribute("titulo", "Panel de Tutor");
        model.addAttribute("tieneHorario", true);
        model.addAttribute("esTutor", true);
        return "panel";
    }

    @GetMapping("/estudiante/panel")
    public String estudiante(Model model) {
        model.addAttribute("titulo", "Panel de Estudiante");
        model.addAttribute("tieneHorario", true);
        return "panel";
    }
}
