package com.chiaramadera.manoamano.dto;

import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.validation.PasswordSegura;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Pedido de registro. El email llega normalizado a la validación, así un email válido con
 * espacios en los extremos o con mayúsculas no se rechaza.
 */
public record RegistroRequest(
        @NotBlank(message = "es obligatorio")
        @Size(max = 100, message = "debe tener como máximo 100 caracteres")
        String nombre,

        @NotBlank(message = "es obligatorio")
        @Email(message = "debe ser un email válido")
        @Size(max = 255, message = "debe tener como máximo 255 caracteres")
        String email,

        // Regla "8+ con letra y número", compartida con el administrador inicial
        @PasswordSegura
        String password) {

    public RegistroRequest {
        email = Usuario.normalizarEmail(email);
    }
}
