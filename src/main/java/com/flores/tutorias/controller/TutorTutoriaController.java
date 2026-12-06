package com.flores.tutorias.controller;

import com.flores.tutorias.dto.TutoriaForm;
import com.flores.tutorias.service.TutoriaService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;


@Controller
@RequestMapping("/tutor/tutorias")
@RequiredArgsConstructor
public class TutorTutoriaController {

    private final TutoriaService service;
    private final LocalValidatorFactoryBean validator;

    // el webdatabinder recibirá lo que se mande por petición, si alguien manda un tutorId por petición, se ignora
    @InitBinder("tutoriaForm")
    void restringirCampos(WebDataBinder binder) {
        binder.setDisallowedFields("tutorId");
    }

    @GetMapping
    public String pagina(Principal principal, Model model) {
        cargarLista(model, principal);
        return "tutor/tutorias";
    }

    @GetMapping("/lista")
    public String lista(Principal principal, Model model) {
        cargarLista(model, principal);
        return "tutor/tutorias :: lista";
    }

    @GetMapping("/nueva")
    public String nueva(Model model) {
        model.addAttribute("tutoriaForm", new TutoriaForm());
        model.addAttribute("materias", service.materias());
        return "tutor/tutoria-form :: form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Principal principal, Model model) {
        model.addAttribute("tutoriaForm", service.obtenerFormDeTutor(id, service.idDe(principal.getName())));
        model.addAttribute("materias", service.materias());
        return "tutor/tutoria-form :: form";
    }

    //no usa el @Valid para que no intente validar todos los campos antes de llegar a la validacion del negocio
    //pa que no metan un id de tutor desde la peticion, se ignora con el metodo de arriba
    @PostMapping
    public String guardar(@ModelAttribute("tutoriaForm") TutoriaForm form,
                          BindingResult result, Principal principal, Model model) {
        Long tutorId = service.idDe(principal.getName());
        form.setTutorId(tutorId); //asigna aca el id del tutor antes de mandar al service que valide
        validator.validate(form, result);                       // Bean Validation (lo que haría @Valid)
        service.validarNegocioDeTutor(form, tutorId, result);   // ahi si manda a validar

        if (result.hasErrors()) {
            model.addAttribute("materias", service.materias());
            return "tutor/tutoria-form :: form";
        }
        service.guardarDeTutor(form, tutorId);
        cargarLista(model, principal);
        return "tutor/tutorias :: lista";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, Principal principal, Model model) {
        service.cancelar(id, service.idDe(principal.getName()));
        cargarLista(model, principal);
        return "tutor/tutorias :: lista";
    }

    //principal será el usuario, asi usa el idDe para sacarle el id (getName)
    private void cargarLista(Model model, Principal principal) {
        model.addAttribute("tutorias", service.listarDeTutor(service.idDe(principal.getName())));
    }
}