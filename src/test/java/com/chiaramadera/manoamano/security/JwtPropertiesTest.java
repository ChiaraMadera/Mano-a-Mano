package com.chiaramadera.manoamano.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Base64;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

/** S3: JWT_SECRET en Base64 con al menos 32 bytes decodificados, validado al arrancar. */
class JwtPropertiesTest {

    private static final String COMO_GENERARLO = "openssl rand -base64 32";

    private static final Duration DOS_HORAS = Duration.ofHours(2);

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withUserConfiguration(ConfiguracionDePrueba.class);

    @Test
    void unSecretoDe32BytesEsValido() {
        String secreto = base64De(32);

        JwtProperties propiedades = new JwtProperties(secreto, DOS_HORAS);

        assertThat(propiedades.secret()).isEqualTo(secreto);
        assertThat(propiedades.expiration()).isEqualTo(DOS_HORAS);
        assertThat(propiedades.clave().getEncoded()).hasSize(32);
        assertThat(propiedades.clave().getAlgorithm()).isEqualTo("HmacSHA256");
    }

    @Test
    void unSecretoDe31BytesSeRechazaConLaGuiaParaGenerarlo() {
        assertThatThrownBy(() -> new JwtProperties(base64De(31), DOS_HORAS))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_SECRET")
                .hasMessageContaining("31 bytes")
                .hasMessageContaining("al menos 32")
                .hasMessageContaining(COMO_GENERARLO);
    }

    @ParameterizedTest
    @ValueSource(strings = {"esto no es base64!", "abcde", "c2VjcmV0bw=x"})
    void unSecretoQueNoEsBase64SeRechazaConLaGuiaParaGenerarlo(String secreto) {
        assertThatThrownBy(() -> new JwtProperties(secreto, DOS_HORAS))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_SECRET")
                .hasMessageContaining("Base64")
                .hasMessageContaining(COMO_GENERARLO)
                .hasMessageNotContaining(secreto);
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void unSecretoFaltanteSeRechazaConLaGuiaParaGenerarlo(String secreto) {
        assertThatThrownBy(() -> new JwtProperties(secreto, DOS_HORAS))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_SECRET")
                .hasMessageContaining(COMO_GENERARLO);
    }

    @Test
    void unaExpiracionNulaCeroONegativaSeRechaza() {
        for (Duration expiracion : new Duration[] {null, Duration.ZERO, Duration.ofMinutes(-5)}) {
            assertThatThrownBy(() -> new JwtProperties(base64De(32), expiracion))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("JWT_EXPIRATION")
                    .hasMessageContaining("PT2H");
        }
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT0.5S", "PT1.5S", "PT0.001S", "PT2H0.5S"})
    void unaExpiracionConFraccionesDeSegundoSeRechaza(String expiracion) {
        // El claim exp del JWT solo guarda segundos enteros: expiraEn y exp tienen que coincidir
        assertThatThrownBy(() -> new JwtProperties(base64De(32), Duration.parse(expiracion)))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("JWT_EXPIRATION")
                .hasMessageContaining("segundos enteros");
    }

    @ParameterizedTest
    @ValueSource(strings = {"PT1S", "PT90S", "PT2H"})
    void unaExpiracionEnSegundosEnterosEsValida(String expiracion) {
        assertThat(new JwtProperties(base64De(32), Duration.parse(expiracion)).expiration())
                .isEqualTo(Duration.parse(expiracion));
    }

    @Test
    void elContextoNoArrancaConUnSecretoCorto() {
        contexto.withPropertyValues("app.jwt.secret=" + base64De(31), "app.jwt.expiration=PT2H")
                .run(ctx -> {
                    assertThat(ctx).hasFailed();
                    assertThat(ctx.getStartupFailure()).rootCause()
                            .isInstanceOf(IllegalArgumentException.class)
                            .hasMessageContaining(COMO_GENERARLO);
                });
    }

    @Test
    void elContextoNoArrancaConUnSecretoQueNoEsBase64() {
        contexto.withPropertyValues("app.jwt.secret=esto no es base64!", "app.jwt.expiration=PT2H")
                .run(ctx -> {
                    assertThat(ctx).hasFailed();
                    assertThat(ctx.getStartupFailure()).rootCause()
                            .isInstanceOf(IllegalArgumentException.class)
                            .hasMessageContaining("Base64")
                            .hasMessageContaining(COMO_GENERARLO);
                });
    }

    @Test
    void elContextoArrancaConUnSecretoDe32BytesYLeeLaExpiracionIso8601() {
        contexto.withPropertyValues("app.jwt.secret=" + base64De(32), "app.jwt.expiration=PT30M")
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    assertThat(ctx.getBean(JwtProperties.class).expiration()).isEqualTo(Duration.ofMinutes(30));
                });
    }

    private static String base64De(int bytes) {
        return Base64.getEncoder().encodeToString("x".repeat(bytes).getBytes(StandardCharsets.UTF_8));
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(JwtProperties.class)
    static class ConfiguracionDePrueba {
    }
}
