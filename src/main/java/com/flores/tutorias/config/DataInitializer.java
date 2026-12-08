package com.flores.tutorias.config;

import com.flores.tutorias.model.Rol;
import com.flores.tutorias.model.Usuario;
import com.flores.tutorias.repository.UsuarioRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final UsuarioRepository repo;
    private final PasswordEncoder encoder;

    // clave del admin: variable de entorno ADMIN_PASSWORD (nunca va en el código del despliegue público)
    @Value("${app.admin.password:}")
    private String claveAdmin;

    // usuarios de prueba: solo en desarrollo (DEMO_USERS=false en el despliegue público)
    @Value("${app.demo.habilitado:false}")
    private boolean demo;

    @Override
    public void run(String... args) {
        if (!claveAdmin.isBlank()) {
            crearSiNoExiste("Admin", "admin@tutorias.com", claveAdmin, Rol.ADMIN);
        } else if (demo) {
            crearSiNoExiste("Admin", "admin@tutorias.com", "admin123", Rol.ADMIN);
        } else if (!repo.existsByEmail("admin@tutorias.com")) {
            log.warn("No se creó el administrador: define la variable de entorno ADMIN_PASSWORD");
        }

        if (demo) {
            crearSiNoExiste("Tutor Demo", "tutor@tutorias.com", "tutor123", Rol.TUTOR);
            crearSiNoExiste("Estudiante Demo", "estudiante@tutorias.com", "estudiante123", Rol.ESTUDIANTE);
        }
    }

    private void crearSiNoExiste(String nombre, String email, String clave, Rol rol) {
        if (!repo.existsByEmail(email)) {
            Usuario u = new Usuario();
            u.setNombre(nombre);
            u.setEmail(email);
            u.setPassword(encoder.encode(clave));
            u.setRol(rol);
            repo.save(u);
        }
    }
}
