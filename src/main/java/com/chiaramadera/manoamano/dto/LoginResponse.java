package com.chiaramadera.manoamano.dto;

import java.time.Instant;

/**
 * Respuesta del login: el token, su tipo ({@value #TIPO_BEARER}), el instante en que expira
 * (ISO 8601 en UTC) y los datos públicos del usuario.
 */
public record LoginResponse(String token, String tipo, Instant expiraEn, UsuarioResponse usuario) {

    public static final String TIPO_BEARER = "Bearer";

    public static LoginResponse bearer(String token, Instant expiraEn, UsuarioResponse usuario) {
        return new LoginResponse(token, TIPO_BEARER, expiraEn, usuario);
    }
}
