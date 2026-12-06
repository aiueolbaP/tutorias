package com.flores.tutorias.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;


@Getter @Setter
public class RegistroForm {

    @NotBlank(message = "El nombre es obligatorio")
    @Size(max = 100, message = "Máximo 100 caracteres")
    private String nombre;

    @NotBlank(message = "El correo es obligatorio")
    @Email(message = "Correo inválido")
    private String email;

    //bcrypt solo deja hasta 72 caracteres
    @Pattern(regexp = "^$|.{6,72}", message = "Entre 6 y 72 caracteres")
    private String password;

    private String confirmarPassword;

    // FK a carrera desde un dropdown
    private Long carreraId;

    // true es tutor, false es estudiante
    private boolean esTutor;
}
