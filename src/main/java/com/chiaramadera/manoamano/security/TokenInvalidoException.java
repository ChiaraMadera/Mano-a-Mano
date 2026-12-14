package com.chiaramadera.manoamano.security;

/**
 * El token no se puede usar: mal formado, mal firmado, expirado o sin los datos esperados.
 * El detalle es solo para diagnóstico; al cliente siempre le llega {@code TOKEN_INVALIDO}.
 */
public class TokenInvalidoException extends RuntimeException {

    public TokenInvalidoException(String detalle) {
        super(detalle);
    }

    public TokenInvalidoException(String detalle, Throwable causa) {
        super(detalle, causa);
    }
}
