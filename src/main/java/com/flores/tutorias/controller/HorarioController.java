package com.flores.tutorias.controller;

import com.flores.tutorias.dto.BloqueForm;
import com.flores.tutorias.service.HorarioService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;

/** Horario del usuario logueado (estudiante o tutor). Todo opera sobre SU id, nunca sobre uno recibido por URL. */
@Controller
@RequestMapping("/horario")
@RequiredArgsConstructor
public class HorarioController {

    private final HorarioService service;

    @GetMapping
    public String pagina(Principal principal, Model model) {
        model.addAttribute("bloqueForm", new BloqueForm());
        cargar(model, principal);
        return "horario";
    }

    @GetMapping("/vista")
    public String vista(Principal principal, Model model) {
        model.addAttribute("bloqueForm", new BloqueForm());
        cargar(model, principal);
        return "horario :: vista";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Principal principal, Model model) {
        model.addAttribute("bloqueForm", service.obtenerForm(id, service.idDe(principal.getName())));
        cargar(model, principal);
        return "horario :: vista";
    }

    @PostMapping
    public String guardar(@Valid @ModelAttribute("bloqueForm") BloqueForm form,
                          BindingResult result, Principal principal, Model model) {
        Long uid = service.idDe(principal.getName());
        service.validarNegocio(form, uid, result);
        if (!result.hasErrors()) {
            service.guardar(form, uid);
            model.addAttribute("bloqueForm", new BloqueForm()); // formulario limpio tras guardar
        }
        cargar(model, principal);
        return "horario :: vista";
    }

    @DeleteMapping("/{id}")
    public String eliminar(@PathVariable Long id, Principal principal, Model model) {
        service.eliminar(id, service.idDe(principal.getName()));
        model.addAttribute("bloqueForm", new BloqueForm());
        cargar(model, principal);
        return "horario :: vista";
    }

    private void cargar(Model model, Principal principal) {
        Long uid = service.idDe(principal.getName());
        model.addAttribute("filas", service.filas(uid));
        model.addAttribute("materias", service.materias());
        model.addAttribute("materiasCursadas", service.materiasCursadas(uid));
    }
}
