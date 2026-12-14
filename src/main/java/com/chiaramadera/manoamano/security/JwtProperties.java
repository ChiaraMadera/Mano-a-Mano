package com.chiaramadera.manoamano.security;

import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.util.Base64;
import javax.crypto.SecretKey;
import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuración de los tokens ({@code app.jwt}). Se valida al enlazar las propiedades, así la
 * aplicación no arranca con un secreto inválido o débil.
 *
 * @param secret     {@code JWT_SECRET}: Base64 de al menos {@value #BYTES_MINIMOS} bytes (HS256)
 * @param expiration {@code JWT_EXPIRATION}: duración ISO 8601 de los tokens, por ejemplo {@code PT2H}
 */
@ConfigurationProperties("app.jwt")
public record JwtProperties(String secret, Duration expiration) {

    /** HS256 necesita una clave de al menos 256 bits. */
    public static final int BYTES_MINIMOS = 32;

    private static final String COMO_GENERARLO = " Generá uno con: openssl rand -base64 32";

    public JwtProperties {
        decodificar(secret);
        if (expiration == null || expiration.isNegative() || expiration.isZero()) {
            throw new IllegalArgumentException("app.jwt.expiration (JWT_EXPIRATION) debe ser una duración "
                    + "positiva en ISO 8601, por ejemplo PT2H.");
        }
        // El claim exp del JWT guarda segundos enteros: con fracciones, expiraEn y exp no coincidirían
        if (expiration.getNano() != 0) {
            throw new IllegalArgumentException("app.jwt.expiration (JWT_EXPIRATION) tiene que estar en segundos "
                    + "enteros, sin fracciones de segundo; por ejemplo PT2H o PT90S.");
        }
    }

    /** Clave HMAC-SHA256 para firmar y verificar los tokens. */
    public SecretKey clave() {
        return Keys.hmacShaKeyFor(decodificar(secret));
    }

    @Override
    public String toString() {
        // Nunca exponer el secreto en logs ni en mensajes de error
        return "JwtProperties[secret=****, expiration=" + expiration + "]";
    }

    private static byte[] decodificar(String secreto) {
        if (secreto == null || secreto.isBlank()) {
            throw new IllegalArgumentException("Falta app.jwt.secret (JWT_SECRET)." + COMO_GENERARLO);
        }
        byte[] clave;
        try {
            clave = Base64.getDecoder().decode(secreto.strip());
        } catch (IllegalArgumentException ex) {
            // Sin la causa: su mensaje puede incluir caracteres del secreto
            throw new IllegalArgumentException("app.jwt.secret (JWT_SECRET) no es un texto Base64 válido."
                    + COMO_GENERARLO);
        }
        if (clave.length < BYTES_MINIMOS) {
            throw new IllegalArgumentException("app.jwt.secret (JWT_SECRET) decodificado tiene " + clave.length
                    + " bytes y HS256 necesita al menos " + BYTES_MINIMOS + "." + COMO_GENERARLO);
        }
        return clave;
    }
}
