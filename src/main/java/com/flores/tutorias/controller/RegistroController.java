package com.flores.tutorias.controller;

import com.flores.tutorias.dto.RegistroForm;
import com.flores.tutorias.service.UsuarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PostMapping;

@Controller
@RequiredArgsConstructor
public class RegistroController {

    private final UsuarioService usuarioService;

    @GetMapping("/registro")
    public String formulario(Model model) {
        model.addAttribute("registroForm", new RegistroForm());
        model.addAttribute("carreras", usuarioService.carreras());
        return "registro";
    }

    @PostMapping("/registro")
    public String registrar(@Valid @ModelAttribute("registroForm") RegistroForm form,
                            BindingResult result, Model model) {
        if (!usuarioService.registrar(form, result)) {
            model.addAttribute("carreras", usuarioService.carreras());
            return "registro";
        }
        return "redirect:/login?registrado";
    }
}
