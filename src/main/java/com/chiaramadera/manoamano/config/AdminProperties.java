package com.chiaramadera.manoamano.config;

import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.validation.PasswordSegura;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Administrador inicial ({@code app.admin}, D05). Las restricciones son las mismas que las del
 * registro; las valida {@link AdministradorInicial} al arrancar y no {@code @Validated}, porque el
 * reporte de Spring Boot de una propiedad inválida muestra el valor rechazado, que sería la contraseña.
 *
 * @param email    {@code ADMIN_EMAIL}, normalizado como en el registro (sin espacios y en minúsculas)
 * @param password {@code ADMIN_PASSWORD}, con la regla de {@link PasswordSegura}
 */
@ConfigurationProperties("app.admin")
public record AdminProperties(
        @NotBlank(message = "es obligatorio")
        @Email(message = "debe ser un email válido")
        @Size(max = 255, message = "debe tener como máximo 255 caracteres")
        String email,

        @PasswordSegura
        String password) {

    public AdminProperties {
        email = Usuario.normalizarEmail(email);
    }

    @Override
    public String toString() {
        // Nunca exponer la contraseña en logs ni en mensajes de error
        return "AdminProperties[email=" + email + ", password=****]";
    }
}
