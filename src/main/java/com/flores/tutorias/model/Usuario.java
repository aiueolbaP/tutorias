package com.flores.tutorias.model;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Entity
@Table(name="usuarios")
@Getter@Setter @NoArgsConstructor
public class Usuario {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 100)
    private String nombre;

    @Column(nullable = false, unique = true)
    private String email;

    @Column(nullable = false)
    private String password; // BCrypt

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Rol rol;

    // null para ADMIN y obligatoria para los demas
    @ManyToOne
    @JoinColumn(name = "id_carrera")
    private Carrera carrera;

    private boolean activo = true;

    //El admin puede borrar usuarios con horarios
    @OneToMany(mappedBy = "usuario", cascade = CascadeType.REMOVE)
    private List<BloqueHorario> bloques = new java.util.ArrayList<>();
}
