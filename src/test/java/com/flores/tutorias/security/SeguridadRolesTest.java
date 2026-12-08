package com.flores.tutorias.security;

import com.flores.tutorias.PostgresTestConfig;
import com.flores.tutorias.model.Carrera;
import com.flores.tutorias.model.Rol;
import com.flores.tutorias.model.Usuario;
import com.flores.tutorias.repository.CarreraRepository;
import com.flores.tutorias.repository.UsuarioRepository;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

/**
 * Matriz de seguridad por rol y protección contra manipulación de campos en el registro público.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Import(PostgresTestConfig.class)
class SeguridadRolesTest {

    @Autowired MockMvc mvc;
    @Autowired CarreraRepository carreraRepo;
    @Autowired UsuarioRepository usuarioRepo;

    // ---------- matriz de rol por ruta ----------

    @Test
    void anonimoACatalogoRedirigeALogin() throws Exception {
        mvc.perform(get("/catalogo"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mvc.perform(get("/catalogo/sugerencias"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));

        mvc.perform(get("/horario"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login"));
    }

    @Test
    @WithMockUser(username = "est@udla.edu.ec", roles = "ESTUDIANTE")
    void estudianteAAdminYTutorDa403() throws Exception {
        mvc.perform(get("/admin/panel")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/usuarios")).andExpect(status().isForbidden());
        mvc.perform(get("/tutor/panel")).andExpect(status().isForbidden());
        mvc.perform(get("/tutor/tutorias")).andExpect(status().isForbidden());
        mvc.perform(get("/estudiante/panel")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "tutor@udla.edu.ec", roles = "TUTOR")
    void tutorAEstudianteYAdminDa403() throws Exception {
        mvc.perform(get("/estudiante/panel")).andExpect(status().isForbidden());
        mvc.perform(get("/admin/panel")).andExpect(status().isForbidden());
        mvc.perform(get("/tutor/panel")).andExpect(status().isOk());
    }

    @Test
    @WithMockUser(username = "admin@tutorias.com", roles = "ADMIN")
    void adminPuedeVerSuPanelPeroNoCatalogoDeEstudiante() throws Exception {
        mvc.perform(get("/admin/panel")).andExpect(status().isOk());
        mvc.perform(get("/catalogo")).andExpect(status().isForbidden());
        mvc.perform(get("/horario")).andExpect(status().isForbidden());
    }

    // ---------- ataque del registro: inyectar rol=ADMIN e id=1 ----------

    @Test
    void registroIgnoraRolAdminEIdInyectadosEnElFormulario() throws Exception {
        Carrera c = carreraRepo.findByNombreIgnoreCase("Software Seguridad").orElseGet(() -> {
            Carrera nueva = new Carrera();
            nueva.setNombre("Software Seguridad");
            return carreraRepo.save(nueva);
        });

        // si existe el usuario 1 (ej. el admin creado al arrancar), guardamos su correo para verificar que no se toca
        String emailId1Antes = usuarioRepo.findById(1L).map(Usuario::getEmail).orElse(null);

        String correoAtacante = "atacante@udla.edu.ec";
        mvc.perform(post("/registro")
                        .with(csrf())
                        .param("id", "1")
                        .param("rol", "ADMIN")
                        .param("nombre", "Atacante")
                        .param("email", correoAtacante)
                        .param("password", "claveSegura123")
                        .param("confirmarPassword", "claveSegura123")
                        .param("carreraId", c.getId().toString())
                        .param("esTutor", "false"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/login?registrado"));

        Usuario creado = usuarioRepo.findByEmail(correoAtacante).orElseThrow();
        assertEquals(Rol.ESTUDIANTE, creado.getRol(), "El registro público jamás debe asignar rol ADMIN");
        assertNotEquals(1L, creado.getId(), "No debe sobrescribir el usuario con id=1");

        if (emailId1Antes != null) {
            assertEquals(emailId1Antes, usuarioRepo.findById(1L).orElseThrow().getEmail());
        }
    }
}
