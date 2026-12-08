package com.flores.tutorias.controller;

import com.flores.tutorias.dto.TutoriaForm;
import com.flores.tutorias.model.Tutoria;
import com.flores.tutorias.service.TutoriaService;
import jakarta.servlet.http.HttpServletResponse;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.web.bind.WebDataBinder;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.Map;


@Controller
@RequestMapping("/tutor/tutorias")
@RequiredArgsConstructor
public class TutorTutoriaController {

    private final TutoriaService service;
    private final LocalValidatorFactoryBean validator;

    // ignora si se manda un tutor id por la peticion, seguridad y demás
    //el binder recibe lo que llegue de la petición, en este caso el tutoriaForm, y desactiva el campo de tutorId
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
        TutoriaForm form = new TutoriaForm();
        model.addAttribute("tutoriaForm", form);
        cargarCombos(model, form);
        return "tutor/tutoria-form :: form";
    }

    @GetMapping("/{id}/editar")
    public String editar(@PathVariable Long id, Principal principal, Model model) {
        //con principal (el usuario autenticado) se saca el id del tutor, para que no se mande por ningun lado mas
        TutoriaForm form = service.obtenerFormDeTutor(id, service.idDe(principal.getName()));
        model.addAttribute("tutoriaForm", form);
        cargarCombos(model, form);
        return "tutor/tutoria-form :: form";
    }

    @PostMapping
    public String guardar(@ModelAttribute("tutoriaForm") TutoriaForm form,
                          BindingResult result, Principal principal, Model model,
                          HttpServletResponse response) {
        //se obtiene el id del tutor
        Long tutorId = service.idDe(principal.getName());
        //se lo setea directamente en el form como se habia desactivado el campo al inicio
        form.setTutorId(tutorId);
        boolean esNueva = form.getId() == null;
        validator.validate(form, result);                       // Bean Validation (lo que haría @Valid)
        service.validarNegocioDeTutor(form, tutorId, result);   // reglas de negocio

        String error = result.hasErrors() ? null : service.guardarDeTutor(form, tutorId);
        if (error != null) {
            result.rejectValue("cupo", "inscritos", error);
        }
        if (result.hasErrors()) {
            // la respuesta (el formulario con sus errores) va al contenedor del formulario, no a la tabla
            response.setHeader("HX-Retarget", "#formulario");
            response.setHeader("HX-Reswap", "innerHTML");
            cargarCombos(model, form);
            return "tutor/tutoria-form :: form";
        }

        response.setHeader("HX-Trigger", "tutoria-guardada"); // vacía el formulario
        if (esNueva) {
            // solo la fila nueva (la guardada tiene el id en el form), se agrega con hx-swap="beforeend"
            Tutoria nueva = service.obtenerPropia(form.getId(), tutorId);
            model.addAttribute("t", nueva);
            model.addAttribute("inscritosPor", Map.of());
            return "fragments/fila-tutoria :: fila";
        }
        cargarLista(model, principal);
        return "tutor/tutorias :: lista";
    }

    @PostMapping("/{id}/cancelar")
    public String cancelar(@PathVariable Long id, Principal principal, Model model) {
        service.cancelar(id, service.idDe(principal.getName()));
        cargarLista(model, principal);
        return "tutor/tutorias :: lista";
    }

    private void cargarLista(Model model, Principal principal) {
        List<Tutoria> tutorias = service.listarDeTutor(service.idDe(principal.getName()));
        model.addAttribute("tutorias", tutorias);
        model.addAttribute("inscritosPor", service.inscritosPor(tutorias));
    }

    private void cargarCombos(Model model, TutoriaForm form) {
        model.addAttribute("materias", service.materias());
        long inscritos = (form.getId() == null) ? 0 : service.inscritos(form.getId());
        model.addAttribute("inscritos", inscritos);
        model.addAttribute("bloqueado", inscritos > 0);
    }
}
