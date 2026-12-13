package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;

import com.chiaramadera.manoamano.service.AdministradorInicialService;
import java.util.ArrayList;
import java.util.List;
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
                    // Validar no crea nada: el alta ocurre recién cuando corre el ApplicationRunner
                    verifyNoInteractions(ctx.getBean(AdministradorInicialService.class));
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

    private ApplicationContextRunner conPropiedades(String email, String password) {
        List<String> propiedades = new ArrayList<>();
        if (email != null) {
            propiedades.add("app.admin.email=" + email);
        }
        if (password != null) {
            propiedades.add("app.admin.password=" + password);
        }
        return contexto.withPropertyValues(propiedades.toArray(String[]::new));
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
