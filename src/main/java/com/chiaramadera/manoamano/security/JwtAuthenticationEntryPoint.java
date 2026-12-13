package com.chiaramadera.manoamano.security;

import com.chiaramadera.manoamano.exception.ErrorNegocio;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.core.AuthenticationException;
import org.springframework.security.web.AuthenticationEntryPoint;
import org.springframework.stereotype.Component;

/**
 * Responde 401 en formato ApiError cuando una ruta protegida llega sin autenticar:
 * {@code TOKEN_INVALIDO} si el {@link JwtAuthenticationFilter} rechazó el token y
 * {@code NO_AUTENTICADO} si no había token.
 */
@Component
public class JwtAuthenticationEntryPoint implements AuthenticationEntryPoint {

    private final EscritorDeApiError escritor;

    public JwtAuthenticationEntryPoint(EscritorDeApiError escritor) {
        this.escritor = escritor;
    }

    @Override
    public void commence(HttpServletRequest request, HttpServletResponse response,
            AuthenticationException ex) throws IOException {
        boolean tokenInvalido = request.getAttribute(JwtAuthenticationFilter.ATRIBUTO_TOKEN_INVALIDO) != null;
        escritor.escribir(request, response,
                tokenInvalido ? ErrorNegocio.TOKEN_INVALIDO : ErrorNegocio.NO_AUTENTICADO);
    }
}
