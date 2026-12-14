package com.chiaramadera.manoamano.exception;

import org.springframework.http.HttpStatus;

/**
 * Catálogo de errores de negocio y de seguridad (ver docs/api.md): el nombre de cada constante es
 * el código que viaja en {@link ApiError#error()}.
 */
public enum ErrorNegocio {

    EMAIL_DUPLICADO(HttpStatus.CONFLICT, "El email ya está registrado"),

    /** Mismo mensaje para email inexistente y contraseña incorrecta: no revela qué emails existen. */
    CREDENCIALES_INVALIDAS(HttpStatus.UNAUTHORIZED, "Email o contraseña incorrectos"),

    NO_AUTENTICADO(HttpStatus.UNAUTHORIZED, "Falta el token de autenticación"),

    TOKEN_INVALIDO(HttpStatus.UNAUTHORIZED, "El token es inválido o expiró"),

    ACCESO_DENEGADO(HttpStatus.FORBIDDEN, "No tenés permiso para realizar esta acción");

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
