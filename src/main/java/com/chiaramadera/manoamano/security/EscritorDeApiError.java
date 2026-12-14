package com.chiaramadera.manoamano.security;

import com.chiaramadera.manoamano.exception.ApiError;
import com.chiaramadera.manoamano.exception.ErrorNegocio;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

/**
 * Escribe un {@link ApiError} desde los filtros de seguridad, que corren antes de Spring MVC y no
 * pasan por el {@code GlobalExceptionHandler}. Usa el {@link JsonMapper} de Spring Boot para que
 * el JSON (incluido el timestamp) salga igual que en el resto de la API.
 */
@Component
public class EscritorDeApiError {

    private final JsonMapper jsonMapper;

    public EscritorDeApiError(JsonMapper jsonMapper) {
        this.jsonMapper = jsonMapper;
    }

    public void escribir(HttpServletRequest request, HttpServletResponse response, ErrorNegocio error)
            throws IOException {
        if (response.isCommitted()) {
            return;
        }
        ApiError cuerpo = ApiError.of(error.status().value(), error.name(), error.mensaje(), request.getRequestURI());
        response.setStatus(error.status().value());
        response.setContentType(MediaType.APPLICATION_JSON_VALUE);
        response.setCharacterEncoding(StandardCharsets.UTF_8.name());
        jsonMapper.writeValue(response.getOutputStream(), cuerpo);
    }
}
