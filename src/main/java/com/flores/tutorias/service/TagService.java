package com.flores.tutorias.service;

import com.flores.tutorias.dto.TagForm;
import com.flores.tutorias.model.Tag;
import com.flores.tutorias.repository.CarreraRepository;
import com.flores.tutorias.repository.MateriaRepository;
import com.flores.tutorias.repository.TagRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.validation.BindingResult;

import java.util.List;

@Service
@RequiredArgsConstructor
public class TagService {

    private final TagRepository repo;
    private final MateriaRepository materiaRepo;
    private final CarreraRepository carreraRepo;

    public List<Tag> listar() {
        return repo.findAll(Sort.by("nombre"));
    }

    public TagForm obtenerForm(Long id) {
        Tag t = repo.findById(id).orElseThrow();
        TagForm f = new TagForm();
        f.setId(t.getId());
        f.setNombre(t.getNombre());
        return f;
    }

    // nombre único sin distinguir mayúsculas ("Redes" y "redes" son el mismo tag)
    public void validarNegocio(TagForm f, BindingResult r) {
        if (r.hasFieldErrors("nombre")) return;
        repo.findByNombreIgnoreCase(f.getNombre().trim()).ifPresent(existente -> {
            if (!existente.getId().equals(f.getId())) {
                r.rejectValue("nombre", "duplicado", "Ya existe un tag con ese nombre");
            }
        });
    }

    @Transactional
    public void guardar(TagForm f) {
        Tag t = (f.getId() == null) ? new Tag() : repo.findById(f.getId()).orElseThrow();
        t.setNombre(f.getNombre().trim().toLowerCase());
        repo.save(t);
    }

    /** @return mensaje de error, o null si se eliminó. */
    @Transactional
    public String eliminar(Long id) {
        if (materiaRepo.existsByTagsId(id) || carreraRepo.existsByTagsId(id)) {
            return "No se puede eliminar: el tag está en uso por materias o carreras";
        }
        repo.deleteById(id);
        return null;
    }
}