package com.chiaramadera.manoamano.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.chiaramadera.manoamano.model.Rol;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.Jwts;
import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** S3: tokens HS256 con sub = id, claim rol y expiración según JWT_EXPIRATION. */
class JwtServiceTest {

    private static final Duration DOS_HORAS = Duration.ofHours(2);

    // Con milisegundos, para verificar que exp se trunca a segundos como en el token
    private static final Instant AHORA = Instant.parse("2026-12-09T15:30:00.750Z");

    private static final JwtProperties PROPIEDADES = new JwtProperties(secreto("clave-de-prueba"), DOS_HORAS);

    private final JwtService servicio = servicioEn(AHORA);

    @Test
    void unTokenEmitidoSeValidaConElIdYElRol() {
        TokenEmitido emitido = servicio.emitir(7L, Rol.ADMIN);

        assertThat(emitido.token()).isNotBlank();
        assertThat(emitido.expiraEn()).isEqualTo(Instant.parse("2026-12-09T17:30:00Z"));
        assertThat(servicio.validar(emitido.token())).isEqualTo(new UsuarioAutenticado(7L, Rol.ADMIN));
    }

    @Test
    void elTokenEsHs256ConSubRolIatYExp() {
        TokenEmitido emitido = servicio.emitir(7L, Rol.USER);

        Jws<Claims> jws = Jwts.parser()
                .verifyWith(PROPIEDADES.clave())
                .clock(() -> java.util.Date.from(AHORA))
                .build()
                .parseSignedClaims(emitido.token());
        assertThat(jws.getHeader().getAlgorithm()).isEqualTo("HS256");
        assertThat(jws.getPayload().getSubject()).isEqualTo("7");
        assertThat(jws.getPayload().get("rol", String.class)).isEqualTo("USER");
        assertThat(jws.getPayload().getIssuedAt().toInstant()).isEqualTo(Instant.parse("2026-12-09T15:30:00Z"));
        assertThat(jws.getPayload().getExpiration().toInstant()).isEqualTo(emitido.expiraEn());
    }

    @Test
    void unTokenSigueValidoUnSegundoAntesDeExpirar() {
        TokenEmitido emitido = servicio.emitir(7L, Rol.USER);

        assertThat(servicioEn(emitido.expiraEn().minusSeconds(1)).validar(emitido.token()))
                .isEqualTo(new UsuarioAutenticado(7L, Rol.USER));
    }

    @Test
    void unTokenExpiradoSeRechaza() {
        TokenEmitido emitido = servicio.emitir(7L, Rol.USER);
        JwtService masTarde = servicioEn(emitido.expiraEn().plusSeconds(1));

        assertThatThrownBy(() -> masTarde.validar(emitido.token()))
                .isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void unTokenFirmadoConOtraClaveSeRechaza() {
        JwtService otro = new JwtService(new JwtProperties(secreto("otra-clave"), DOS_HORAS),
                Clock.fixed(AHORA, ZoneOffset.UTC));
        String ajeno = otro.emitir(7L, Rol.ADMIN).token();

        assertThatThrownBy(() -> servicio.validar(ajeno)).isInstanceOf(TokenInvalidoException.class);
    }

    @Test
    void unTokenConElPayloadAlteradoSeRechaza() {
        String[] partes = servicio.emitir(7L, Rol.USER).token().split("\\.");
        String payloadAdmin = Base64.getUrlEncoder().withoutPadding().encodeToString(
                "{\"sub\":\"7\",\"rol\":\"ADMIN\",\"exp\":9999999999}".getBytes(StandardCharsets.UTF_8));
        String alterado = partes[0] + "." + payloadAdmin + "." + partes[2];

        assertThatThrownBy(() -> servicio.validar(alterado)).isInstanceOf(TokenInvalidoException.class);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = {"   ", "basura", "a.b.c", "eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiI3In0"})
    void unTokenMalformadoSeRechaza(String token) {
        assertThatThrownBy(() -> servicio.validar(token)).isInstanceOf(TokenInvalidoException.class);
    }

    private static JwtService servicioEn(Instant instante) {
        return new JwtService(PROPIEDADES, Clock.fixed(instante, ZoneOffset.UTC));
    }

    private static String secreto(String semilla) {
        return Base64.getEncoder().encodeToString(
                (semilla + "-".repeat(32)).getBytes(StandardCharsets.UTF_8));
    }
}
