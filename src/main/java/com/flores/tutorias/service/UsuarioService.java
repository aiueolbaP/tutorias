package com.flores.tutorias.service;

import com.flores.tutorias.dto.RegistroForm;
import com.flores.tutorias.dto.UsuarioForm;
import com.flores.tutorias.model.Carrera;
import com.flores.tutorias.model.Rol;
import com.flores.tutorias.model.Usuario;
import com.flores.tutorias.repository.*;
import org.springframework.transaction.annotation.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Sort;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.validation.BindingResult;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class UsuarioService {

    private final UsuarioRepository repo;
    private final CarreraRepository carreraRepo;
    private final PasswordEncoder encoder;
    private final TutoriaRepository tutoriaRepo;
    private final InscripcionRepository inscripcionRepo;

    @Value("${app.dominio-institucional}") //para el correo institucional, está en el application.properties
    private String dominio;

    public List<Usuario> listar() {
        return repo.findAll(Sort.by("nombre"));
    }

    // opciones del dropdown de carreras
    public List<Carrera> carreras() {
        return carreraRepo.findAll(Sort.by("nombre"));
    }

    public UsuarioForm obtenerForm(Long id) {
        Usuario u = repo.findById(id).orElseThrow();
        UsuarioForm f = new UsuarioForm();
        f.setId(u.getId());
        f.setNombre(u.getNombre());
        f.setEmail(u.getEmail());
        f.setRol(u.getRol());
        f.setCarreraId(u.getCarrera() == null ? null : u.getCarrera().getId());
        f.setActivo(u.isActivo());
        return f;
    }

    public void validarNegocio(UsuarioForm f, BindingResult result) {
        boolean esNuevo = f.getId() == null;

        if (esNuevo && (f.getPassword() == null || f.getPassword().isBlank())) {
            result.rejectValue("password", "requerida", "La contraseña es obligatoria");
        } //contraseña obligatoria

        if (!result.hasFieldErrors("email")) {
            String email = f.getEmail().trim().toLowerCase();
            repo.findByEmail(email).ifPresent(existente -> {
                if (!existente.getId().equals(f.getId())) {
                    result.rejectValue("email", "duplicado", "Ya existe un usuario con ese correo");
                }
            });

            if (f.getRol() != null && f.getRol() != Rol.ADMIN && !email.endsWith("@" + dominio)) {
                result.rejectValue("email", "dominio",
                        "Estudiantes y tutores deben usar su correo institucional (@" + dominio + ")");
            }
        }

        if (f.getRol() != null && f.getRol() != Rol.ADMIN) {
            if (f.getCarreraId() == null) {
                result.rejectValue("carreraId", "requerida", "Selecciona la carrera");
            } else if (!carreraRepo.existsById(f.getCarreraId())) {
                result.rejectValue("carreraId", "invalida", "La carrera seleccionada no existe");
            }
        }
    }

    @Transactional
    public void guardar(UsuarioForm f) {
        Usuario u = (f.getId() == null) ? new Usuario() : repo.findById(f.getId()).orElseThrow();
        boolean seDesactivaTutor = f.getId() != null && u.isActivo() && !f.isActivo()
                && (u.getRol() == Rol.TUTOR || f.getRol() == Rol.TUTOR);
        u.setNombre(f.getNombre().trim());
        u.setEmail(f.getEmail().trim().toLowerCase());
        u.setRol(f.getRol());
        u.setCarrera(f.getRol() == Rol.ADMIN ? null : carreraRepo.getReferenceById(f.getCarreraId()));
        u.setActivo(f.isActivo());
        if (f.getPassword() != null && !f.getPassword().isBlank()) {
            u.setPassword(encoder.encode(f.getPassword()));
        }
        repo.save(u);
        if (seDesactivaTutor) {
            tutoriaRepo.cancelarFuturasDeTutor(u.getId(), LocalDate.now(InscripcionService.ZONA));
        }
    }

    // devuelve true si se creó la cuenta, si no los errores van en el binding result
    public boolean registrar(RegistroForm f, BindingResult r) {
        if (!r.hasFieldErrors("password")
                && f.getPassword() != null && !f.getPassword().isBlank()
                && !f.getPassword().equals(f.getConfirmarPassword())) {
            r.rejectValue("confirmarPassword", "noCoincide", "Las contraseñas no coinciden");
        }

        UsuarioForm u = new UsuarioForm();
        u.setId(null);
        u.setNombre(f.getNombre());
        u.setEmail(f.getEmail());
        u.setPassword(f.getPassword());
        u.setCarreraId(f.getCarreraId());
        u.setRol(f.isEsTutor() ? Rol.TUTOR : Rol.ESTUDIANTE);
        u.setActivo(true);

        // antes de guardarlo se lo valida con lo del correo institucional y demás, solo se necesita pasar el mismo form y
        //binding result
        validarNegocio(u, r);
        if (r.hasErrors()) return false;

        guardar(u);
        return true;
    }

    // no se elimina la propia cuenta, se deberia marcar como desactivada

    @Transactional
    public String eliminar(Long id, String emailActual) {
        Usuario u = repo.findById(id).orElseThrow();
        if (u.getEmail().equals(emailActual)) {
            return "No puedes eliminar tu propia cuenta";
        }
        //si tiene tutorias igual no se elimina
        if (tutoriaRepo.existsByTutorId(id)) {
            return "No se puede eliminar: tiene tutorías publicadas. Mejor desactívalo desde Editar (desmarca Activo)";
        }
        //al desactivar la cuenta, desaparecen las inscripciones del estudiante
        inscripcionRepo.deleteByEstudianteId(id); // libera los cupos que ocupaba
        // el horario (bloques) se borra solo por el cascade = REMOVE de Usuario.bloques
        repo.delete(u); //elimina del repo
        return null;
    }

    public Long idDe(String email) {
        return repo.findByEmail(email).orElseThrow().getId();
    }
}
