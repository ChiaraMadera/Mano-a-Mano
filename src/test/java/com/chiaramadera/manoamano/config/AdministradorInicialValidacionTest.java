package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;

import com.chiaramadera.manoamano.service.AdministradorInicialService;
import java.util.HashMap;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.core.env.MapPropertySource;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;

/**
 * S5: si ADMIN_EMAIL o ADMIN_PASSWORD faltan o no son válidas, la aplicación no arranca y el
 * mensaje nombra la variable a corregir sin mostrar nunca la contraseña.
 */
@ExtendWith(OutputCaptureExtension.class)
class AdministradorInicialValidacionTest {

    private static final String EMAIL_VALIDO = "admin@prueba.local";

    private static final String PASSWORD_VALIDA = "AdminDePrueba123";

    private static final String EMOJI = "\uD83D\uDE00";

    private final ApplicationContextRunner contexto = new ApplicationContextRunner()
            .withUserConfiguration(ConfiguracionDePrueba.class);

    @Test
    void conVariablesValidasElContextoArranca() {
        contexto.withPropertyValues("app.admin.email=" + EMAIL_VALIDO, "app.admin.password=" + PASSWORD_VALIDA)
                .run(ctx -> {
                    assertThat(ctx).hasNotFailed();
                    AdminProperties propiedades = ctx.getBean(AdminProperties.class);
                    assertThat(propiedades.email()).isEqualTo(EMAIL_VALIDO);
                    assertThat(propiedades.password()).isEqualTo(PASSWORD_VALIDA);
                    // Nunca exponer la contraseña en logs
                    assertThat(propiedades.toString()).doesNotContain(PASSWORD_VALIDA).contains(EMAIL_VALIDO);
                    // S8(a): el alta corre durante el refresh del contexto, antes de iniciar el servidor web
                    verify(ctx.getBean(AdministradorInicialService.class))
                            .crearSiNoExiste(EMAIL_VALIDO, PASSWORD_VALIDA);
                });
    }

    static Stream<Arguments> emailsInvalidos() {
        return Stream.of(
                Arguments.of("falta", null),
                Arguments.of("vacío", ""),
                Arguments.of("en blanco", "   "),
                Arguments.of("sin arroba", "admin-sin-arroba"),
                Arguments.of("de 256 caracteres",
                        "a".repeat(64) + "@" + "b".repeat(63) + "." + "b".repeat(63) + "." + "c".repeat(63)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("emailsInvalidos")
    void unAdminEmailInvalidoImpideArrancarYNombraLaVariable(String caso, String email) {
        conPropiedades(email, PASSWORD_VALIDA).run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ctx.getStartupFailure()).rootCause().isInstanceOf(IllegalStateException.class);
            String mensajes = mensajes(ctx.getStartupFailure());
            assertThat(mensajes).contains("ADMIN_EMAIL").doesNotContain("ADMIN_PASSWORD")
                    .doesNotContain(PASSWORD_VALIDA);
        });
    }

    static Stream<Arguments> passwordsInvalidas() {
        return Stream.of(
                Arguments.of("falta", null),
                Arguments.of("vacía", ""),
                Arguments.of("en blanco", "        "),
                Arguments.of("débil: solo 6 números", "789456"),
                Arguments.of("8 letras sin número", "abcdefgh"),
                Arguments.of("8 números sin letra", "12345678"),
                Arguments.of("7 caracteres", "abcdef1"),
                Arguments.of("73 caracteres", "a".repeat(72) + "1"),
                Arguments.of("más de 72 bytes", "ñ".repeat(36) + "1"),
                Arguments.of("5 caracteres visibles con 3 emoji", "a1" + EMOJI + EMOJI + EMOJI));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("passwordsInvalidas")
    void unaAdminPasswordInvalidaImpideArrancarSinMostrarla(String caso, String password) {
        conPropiedades(EMAIL_VALIDO, password).run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ctx.getStartupFailure()).rootCause().isInstanceOf(IllegalStateException.class);
            String mensajes = mensajes(ctx.getStartupFailure());
            assertThat(mensajes).contains("ADMIN_PASSWORD").doesNotContain("ADMIN_EMAIL");
            if (password != null && !password.isBlank()) {
                assertThat(mensajes).doesNotContain(password);
            }
        });
    }

    /** S8(e): el valor con espacios llega al binding; la normalización lo deja vacío. */
    @Test
    void unAdminEmailEnBlancoEsObligatorio() {
        conPropiedades("   ", PASSWORD_VALIDA).run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ctx.getStartupFailure()).rootCause()
                    .hasMessage("No se puede crear el administrador inicial. "
                            + "Corregí ADMIN_EMAIL (app.admin.email): es obligatorio.");
        });
    }

    /**
     * S8(e): ocho espacios cumplen el largo, así que solo fallan "obligatoria" y "letra y número". Si el
     * valor llegara recortado (vacío), también fallaría el largo.
     */
    @Test
    void unaAdminPasswordEnBlancoLlegaConSusEspaciosYEsObligatoria() {
        conPropiedades(EMAIL_VALIDO, "        ").run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(ctx.getStartupFailure()).rootCause()
                    .hasMessageContaining("Corregí ADMIN_PASSWORD (app.admin.password): "
                            + "debe tener al menos una letra y un número, es obligatoria.")
                    .message().doesNotContain("debe tener entre 8 y 72 caracteres");
        });
    }

    @Test
    void unaAdminPasswordDebilExplicaLaRegla() {
        conPropiedades(EMAIL_VALIDO, "789456").run(ctx -> assertThat(mensajes(ctx.getStartupFailure()))
                .contains("ADMIN_PASSWORD")
                .contains("debe tener al menos una letra y un número")
                .contains("debe tener entre 8 y 72 caracteres")
                .doesNotContain("789456"));
    }

    @Test
    void siFaltanLasDosVariablesElMensajeNombraAmbas() {
        conPropiedades(null, null).run(ctx -> {
            assertThat(ctx).hasFailed();
            assertThat(mensajes(ctx.getStartupFailure())).contains("ADMIN_EMAIL").contains("ADMIN_PASSWORD");
        });
    }

    @Test
    void elLogDelArranqueFallidoNombraLaVariableYNoMuestraLaPassword(CapturedOutput salida) {
        SpringApplicationBuilder aplicacion = new SpringApplicationBuilder(ConfiguracionDePrueba.class)
                .web(WebApplicationType.NONE);

        // Línea de comandos: gana sobre src/test/resources/application.properties
        assertThatThrownBy(() -> aplicacion.run("--app.admin.email=" + EMAIL_VALIDO,
                "--app.admin.password=clavedebil"))
                .hasRootCauseInstanceOf(IllegalStateException.class);

        assertThat(salida.getAll()).contains("ADMIN_PASSWORD").doesNotContain("clavedebil");
    }

    /**
     * Carga las propiedades con un {@link MapPropertySource} y no con {@code withPropertyValues}, que
     * recorta los espacios: así los valores "en blanco" llegan tal cual al binding (S8(e)).
     */
    private ApplicationContextRunner conPropiedades(String email, String password) {
        Map<String, Object> propiedades = new HashMap<>();
        if (email != null) {
            propiedades.put("app.admin.email", email);
        }
        if (password != null) {
            propiedades.put("app.admin.password", password);
        }
        return contexto.withInitializer(ctx -> ctx.getEnvironment().getPropertySources()
                .addFirst(new MapPropertySource("admin-de-prueba", propiedades)));
    }

    /** Mensajes de toda la cadena de causas, para verificar que ninguno muestre la contraseña. */
    private static String mensajes(Throwable error) {
        StringBuilder texto = new StringBuilder();
        for (Throwable causa = error; causa != null; causa = causa.getCause()) {
            texto.append(causa).append('\n');
            if (causa.getCause() == causa) {
                break;
            }
        }
        return texto.toString();
    }

    @Configuration(proxyBeanMethods = false)
    @Import(AdministradorInicial.class)
    static class ConfiguracionDePrueba {

        @Bean
        LocalValidatorFactoryBean validator() {
            return new LocalValidatorFactoryBean();
        }

        @Bean
        AdministradorInicialService administradorInicialService() {
            return mock(AdministradorInicialService.class);
        }
    }
}
