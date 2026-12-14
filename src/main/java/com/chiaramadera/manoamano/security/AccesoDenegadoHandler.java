package com.chiaramadera.manoamano.security;

import com.chiaramadera.manoamano.exception.ErrorNegocio;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.web.access.AccessDeniedHandler;
import org.springframework.stereotype.Component;

/** Responde 403 {@code ACCESO_DENEGADO} en formato ApiError cuando el rol no alcanza (por ejemplo, un USER en /admin). */
@Component
public class AccesoDenegadoHandler implements AccessDeniedHandler {

    private final EscritorDeApiError escritor;

    public AccesoDenegadoHandler(EscritorDeApiError escritor) {
        this.escritor = escritor;
    }

    @Override
    public void handle(HttpServletRequest request, HttpServletResponse response, AccessDeniedException ex)
            throws IOException {
        escritor.escribir(request, response, ErrorNegocio.ACCESO_DENEGADO);
    }
}
