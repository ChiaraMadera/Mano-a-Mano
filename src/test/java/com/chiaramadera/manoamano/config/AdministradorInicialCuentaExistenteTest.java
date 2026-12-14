package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import com.chiaramadera.manoamano.ManoAManoApplication;
import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import java.util.Map;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.ConfigurableApplicationContext;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;

/**
 * S5 y S8(a) con arranques reales de la aplicación contra una misma base PostgreSQL: un ADMIN existente
 * no se toca al reiniciar, y una cuenta USER con {@code ADMIN_EMAIL} impide arrancar.
 */
@ExtendWith(OutputCaptureExtension.class)
class AdministradorInicialCuentaExistenteTest {

    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(DockerImageName.parse("postgres:16"));

    private static JdbcTemplate jdbc;

    @BeforeAll
    static void iniciarBase() {
        POSTGRES.start();
        jdbc = new JdbcTemplate(new DriverManagerDataSource(
                POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword()));
    }

    @AfterAll
    static void detenerBase() {
        POSTGRES.stop();
    }

    @Test
    void unaCuentaUserConAdminEmailImpideArrancarSinMostrarLaPasswordYNoSeToca(CapturedOutput salida) {
        try (ConfigurableApplicationContext contexto = arrancar("primero@prueba.local", "AdminPrimero123")) {
            PasswordEncoder encoder = contexto.getBean(PasswordEncoder.class);
            contexto.getBean(UsuarioRepository.class)
                    .save(new Usuario("Ana", "ana@prueba.local", encoder.encode("ClaveDeAna123"), Rol.USER));
        }
        Map<String, Object> antes = fila("ana@prueba.local");

        Throwable error = catchThrowable(() -> arrancar("ana@prueba.local", "AdminNuevo456").close());

        assertThat(error).isNotNull();
        assertThat(causaRaiz(error)).isInstanceOf(IllegalStateException.class)
                .hasMessage("No se puede crear el administrador inicial: ya existe una cuenta con ADMIN_EMAIL "
                        + "(app.admin.email) ana@prueba.local y rol USER. Usá otro ADMIN_EMAIL o corregí esa cuenta.");
        assertThat(salida.getAll()).contains("rol USER").doesNotContain("AdminNuevo456");
        assertThat(fila("ana@prueba.local")).isEqualTo(antes).containsEntry("rol", "USER");
    }

    @Test
    void unAdminExistenteNoSeTocaAlReiniciarConOtraPassword() {
        arrancar("reinicio@prueba.local", "AdminOriginal123").close();
        Map<String, Object> antes = fila("reinicio@prueba.local");
        assertThat(antes).containsEntry("rol", "ADMIN");

        arrancar("reinicio@prueba.local", "AdminDistinta456").close();

        assertThat(fila("reinicio@prueba.local")).isEqualTo(antes);
        assertThat(jdbc.queryForObject("SELECT COUNT(*) FROM usuario WHERE email = ?", Integer.class,
                "reinicio@prueba.local")).isEqualTo(1);
    }

    private static ConfigurableApplicationContext arrancar(String email, String password) {
        return new SpringApplicationBuilder(ManoAManoApplication.class).run(
                "--spring.datasource.url=" + POSTGRES.getJdbcUrl(),
                "--spring.datasource.username=" + POSTGRES.getUsername(),
                "--spring.datasource.password=" + POSTGRES.getPassword(),
                "--server.port=0",
                "--app.admin.email=" + email,
                "--app.admin.password=" + password);
    }

    private static Map<String, Object> fila(String email) {
        return jdbc.queryForMap("SELECT id, nombre, password_hash, rol FROM usuario WHERE email = ?", email);
    }

    private static Throwable causaRaiz(Throwable error) {
        Throwable causa = error;
        while (causa.getCause() != null && causa.getCause() != causa) {
            causa = causa.getCause();
        }
        return causa;
    }
}
