package com.chiaramadera.manoamano.exception;

import java.time.Instant;

/**
 * Formato único de los errores de la API (ver docs/api.md).
 */
public record ApiError(int status, String error, String mensaje, Instant timestamp, String path) {

    public static ApiError of(int status, String error, String mensaje, String path) {
        return new ApiError(status, error, mensaje, Instant.now(), path);
    }
}
