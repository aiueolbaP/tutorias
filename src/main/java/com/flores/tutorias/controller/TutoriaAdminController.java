package com.flores.tutorias.controller;

import com.flores.tutorias.dto.TutoriaForm;
import com.flores.tutorias.model.Tutoria;
import com.flores.tutorias.service.TutoriaService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@Controller
@RequestMapping("/admin/tutorias")
@RequiredArgsConstructor
public class TutoriaAdminController {

    private final TutoriaService service;

    @GetMapping
    public String pagina(Model model) {
        cargarLista(model);
        return "admin/tutorias";
    }

    @GetMapping("/lista")
    public String lista(Model model) {
        cargarLista(model);
        return "admin/tutorias :: lista";
    }

    @GetMapping("/nueva")
    public String nueva(Model model) {
        TutoriaForm form = new TutoriaForm();
        model.addAttribute("tutoriaForm", form);
        cargarCombos(model, form);
        return "admin/tutoria-form :: form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Model model) {
        TutoriaForm form = service.obtenerForm(id);
        model.addAttribute("tutoriaForm", form);
        cargarCombos(model, form);
        return "admin/tutoria-form :: form";
    }

    // deveulve el fragmento de html con el dropdown de las materias
    @GetMapping("/materias")
    public String materias(@RequestParam(required = false) Long carreraId, Model model) {
        model.addAttribute("materias", service.materiasPorCarrera(carreraId));
        return "admin/tutoria-form :: opcionesMaterias";
    }

    @PostMapping
    public String guardar(@Valid @ModelAttribute("tutoriaForm") TutoriaForm form,
                          BindingResult result, Model model) {
        service.validarNegocio(form, result);
        if (result.hasErrors()) {
            cargarCombos(model, form);
            return "admin/tutoria-form :: form";
        }
        String error = service.guardar(form);
        if (error != null) {
            result.rejectValue("cupo", "inscritos", error);
            cargarCombos(model, form);
            return "admin/tutoria-form :: form";
        }
        cargarLista(model);
        return "admin/tutorias :: lista";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, Model model) {
        service.cancelarComoAdmin(id);
        cargarLista(model);
        return "admin/tutorias :: lista";
    }

    @DeleteMapping("/{id}")
    public String eliminar(@PathVariable Long id, Model model) {
        String error = service.eliminar(id);
        if (error != null) model.addAttribute("error", error);
        cargarLista(model);
        return "admin/tutorias :: lista";
    }

    private void cargarLista(Model model) {
        List<Tutoria> tutorias = service.listar();
        model.addAttribute("tutorias", tutorias);
        model.addAttribute("inscritosPor", service.inscritosPor(tutorias));
    }

    private void cargarCombos(Model model, TutoriaForm form) {
        model.addAttribute("carreras", service.carreras());
        model.addAttribute("tutores", service.tutores());
        model.addAttribute("materias", service.materiasPorCarrera(form.getCarreraId()));
        long inscritos = (form.getId() == null) ? 0 : service.inscritos(form.getId());
        model.addAttribute("inscritos", inscritos);
        model.addAttribute("bloqueado", inscritos > 0);
    }
}