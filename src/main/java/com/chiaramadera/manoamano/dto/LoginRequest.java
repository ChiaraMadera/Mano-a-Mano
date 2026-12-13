package com.chiaramadera.manoamano.dto;

import com.chiaramadera.manoamano.model.Usuario;
import jakarta.validation.constraints.NotBlank;

/** Pedido de login; el email se normaliza igual que en el registro. */
public record LoginRequest(
        @NotBlank(message = "es obligatorio")
        String email,

        @NotBlank(message = "es obligatoria")
        String password) {

    public LoginRequest {
        email = Usuario.normalizarEmail(email);
    }
}
