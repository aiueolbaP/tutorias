package com.flores.tutorias.controller;

import com.flores.tutorias.dto.TagForm;
import com.flores.tutorias.service.TagService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

@Controller
@RequestMapping("/admin/tags")
@RequiredArgsConstructor
public class TagController {

    private final TagService service;

    @GetMapping
    public String pagina(Model model) {
        model.addAttribute("tags", service.listar());
        return "admin/tags";
    }

    @GetMapping("/lista")
    public String lista(Model model) {
        model.addAttribute("tags", service.listar());
        return "admin/tags :: lista";
    }

    @GetMapping("/nuevo")
    public String nuevo(Model model) {
        model.addAttribute("tagForm", new TagForm());
        return "admin/tag-form :: form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        model.addAttribute("tagForm", service.obtenerForm(id));
        return "admin/tag-form :: form";
    }

    @PostMapping
    public String guardar(@Valid @ModelAttribute("tagForm") TagForm form,
                          BindingResult result, Model model) {
        service.validarNegocio(form, result);
        if (result.hasErrors()) {
            return "admin/tag-form :: form";
        }
        service.guardar(form);
        model.addAttribute("tags", service.listar());
        return "admin/tags :: lista";
    }

    @DeleteMapping("/{id}")
    public String eliminar(@PathVariable Long id, Model model) {
        String error = service.eliminar(id);
        if (error != null) model.addAttribute("error", error);
        model.addAttribute("tags", service.listar());
        return "admin/tags :: lista";
    }
}