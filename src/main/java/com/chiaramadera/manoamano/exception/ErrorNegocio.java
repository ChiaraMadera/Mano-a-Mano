package com.chiaramadera.manoamano.exception;

import org.springframework.http.HttpStatus;

/**
 * Catálogo de errores de negocio (ver docs/api.md): el nombre de cada constante es el código
 * que viaja en {@link ApiError#error()}.
 */
public enum ErrorNegocio {

    EMAIL_DUPLICADO(HttpStatus.CONFLICT, "El email ya está registrado");

    private final HttpStatus status;

    private final String mensaje;

    ErrorNegocio(HttpStatus status, String mensaje) {
        this.status = status;
        this.mensaje = mensaje;
    }

    public HttpStatus status() {
        return status;
    }

    public String mensaje() {
        return mensaje;
    }
}
