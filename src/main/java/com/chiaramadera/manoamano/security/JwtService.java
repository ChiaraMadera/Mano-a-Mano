package com.chiaramadera.manoamano.security;

import com.chiaramadera.manoamano.model.Rol;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.JwtParser;
import io.jsonwebtoken.Jwts;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Date;
import javax.crypto.SecretKey;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;

/**
 * Emite y valida los JWT de la API: HS256 con {@code JWT_SECRET}, {@code sub} = id del usuario,
 * claim {@code rol} y expiración según {@code JWT_EXPIRATION}.
 */
@Service
public class JwtService {

    private static final String CLAIM_ROL = "rol";

    private final SecretKey clave;

    private final Duration expiracion;

    private final Clock reloj;

    private final JwtParser parser;

    @Autowired
    public JwtService(JwtProperties propiedades) {
        this(propiedades, Clock.systemUTC());
    }

    /** Con un reloj propio, para probar la expiración sin esperar. */
    public JwtService(JwtProperties propiedades, Clock reloj) {
        this.clave = propiedades.clave();
        this.expiracion = propiedades.expiration();
        this.reloj = reloj;
        // verifyWith exige firma: rechaza tokens sin firmar o firmados con otra clave
        this.parser = Jwts.parser()
                .verifyWith(clave)
                .clock(() -> Date.from(reloj.instant()))
                .build();
    }

    /** Emite un token para el usuario; {@code iat} y {@code exp} van en segundos, como en el JWT. */
    public TokenEmitido emitir(Long id, Rol rol) {
        Instant emitidoEn = reloj.instant().truncatedTo(ChronoUnit.SECONDS);
        Instant expiraEn = emitidoEn.plus(expiracion);
        String token = Jwts.builder()
                .subject(String.valueOf(id))
                .claim(CLAIM_ROL, rol.name())
                .issuedAt(Date.from(emitidoEn))
                .expiration(Date.from(expiraEn))
                .signWith(clave, Jwts.SIG.HS256)
                .compact();
        return new TokenEmitido(token, expiraEn);
    }

    /**
     * Verifica firma y expiración y devuelve el usuario del token.
     *
     * @throws TokenInvalidoException si el token está mal formado, mal firmado, expirado o sin los
     *                                datos esperados
     */
    public UsuarioAutenticado validar(String token) {
        if (token == null || token.isBlank()) {
            throw new TokenInvalidoException("Token vacío");
        }
        try {
            Claims claims = parser.parseSignedClaims(token).getPayload();
            if (claims.getExpiration() == null) {
                // Sin exp el token no vencería nunca
                throw new TokenInvalidoException("Token sin expiración");
            }
            String rol = claims.get(CLAIM_ROL, String.class);
            if (claims.getSubject() == null || rol == null) {
                throw new TokenInvalidoException("Token sin sub o sin rol");
            }
            return new UsuarioAutenticado(Long.valueOf(claims.getSubject()), Rol.valueOf(rol));
        } catch (JwtException | IllegalArgumentException ex) {
            // NumberFormatException y el valueOf del rol son IllegalArgumentException
            throw new TokenInvalidoException("Token inválido: " + ex.getClass().getSimpleName(), ex);
        }
    }
}
