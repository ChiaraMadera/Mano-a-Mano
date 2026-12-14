package com.chiaramadera.manoamano.security;

import static org.assertj.core.api.Assertions.assertThat;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import com.chiaramadera.manoamano.config.AdminProperties;
import java.time.Duration;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.ConfigurableEnvironment;
import org.springframework.core.env.PropertySource;
import org.springframework.test.context.TestPropertySource;

/**
 * S7 (a): el contexto real lee JWT_SECRET, JWT_EXPIRATION y ADMIN_* a través del mapeo de
 * {@code application.yml}; el {@code application.properties} de test no define {@code app.*}.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class JwtPropertiesMapeoTest {

    /** El mismo valor de JWT_SECRET que define src/test/resources/application.properties. */
    private static final String SECRETO_DE_TEST = "c2VjcmV0by1kZS1wcnVlYmEtc29sby1wYXJhLXRlc3RzLW1hbm8tYS1tYW5v";

    @Autowired
    private JwtProperties jwtProperties;

    @Autowired
    private AdminProperties adminProperties;

    @Autowired
    private ConfigurableEnvironment entorno;

    @Test
    void sinJwtExpirationLaExpiracionEsElDefaultPT2HDelYml() {
        assertThat(jwtProperties.expiration()).isEqualTo(Duration.ofHours(2));
        assertThat(jwtProperties.secret()).isEqualTo(SECRETO_DE_TEST);
        assertThat(adminProperties.email()).isEqualTo("admin@test.local");
        assertThat(adminProperties.password()).isEqualTo("AdminDeTest123");
    }

    @Test
    void lasPropiedadesAppSalenDelMapeoDelYmlYNoDeLasPropiedadesDeTest() {
        for (String clave : new String[] {"app.jwt.secret", "app.jwt.expiration", "app.admin.email",
                "app.admin.password"}) {
            assertThat(fuenteGanadora(clave)).as(clave).contains("application.yml");
        }
        assertThat(entorno.containsProperty("JWT_EXPIRATION")).isFalse();
    }

    /**
     * Nombre de la fuente de mayor precedencia que define la clave, sin contar la fuente
     * {@code configurationProperties} que Boot agrega como vista de todas las demás.
     */
    private String fuenteGanadora(String clave) {
        for (PropertySource<?> fuente : entorno.getPropertySources()) {
            if (!"configurationProperties".equals(fuente.getName()) && fuente.containsProperty(clave)) {
                return fuente.getName();
            }
        }
        return "ninguna";
    }

    @Nested
    @TestPropertySource(properties = {"JWT_EXPIRATION=PT15M",
        "JWT_SECRET=b3Ryby1zZWNyZXRvLWRlLXBydWViYS1zb2xvLXBhcmEtdGVzdHMtbWFuby1hLW1hbm8="})
    class ConVariablesDeEntorno {

        @Autowired
        private JwtProperties propiedades;

        @Test
        void jwtExpirationYJwtSecretSeRespetan() {
            assertThat(propiedades.expiration()).isEqualTo(Duration.ofMinutes(15));
            assertThat(propiedades.secret())
                    .isEqualTo("b3Ryby1zZWNyZXRvLWRlLXBydWViYS1zb2xvLXBhcmEtdGVzdHMtbWFuby1hLW1hbm8=");
        }
    }
}
