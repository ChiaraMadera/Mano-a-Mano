package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.web.server.context.WebServerInitializedEvent;
import org.springframework.context.ApplicationListener;
import org.springframework.context.SmartLifecycle;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * S8(a): el administrador inicial existe antes de que el servidor web acepte pedidos.
 *
 * <p>Con un servidor real (puerto aleatorio), una sonda {@link SmartLifecycle} de la fase más baja
 * posible mira la base cuando arrancan los lifecycles, y escucha {@link WebServerInitializedEvent}.
 * El servidor web empieza a aceptar conexiones en su propio lifecycle, de una fase posterior
 * ({@code SmartLifecycle.DEFAULT_PHASE - 2048}), y recién entonces se publica el evento. Si el admin ya
 * está en la base cuando corre la sonda, se creó antes de que el servidor aceptara pedidos; con un
 * {@code ApplicationRunner}, que corre después del refresh, la sonda lo vería ausente.
 */
@Import({TestcontainersConfiguration.class, AdministradorInicialOrdenTest.ConfiguracionSonda.class})
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@TestPropertySource(properties = {
    "app.admin.email=orden@prueba.local",
    "app.admin.password=AdminOrden123"
})
class AdministradorInicialOrdenTest {

    private static final String EMAIL = "orden@prueba.local";

    @Autowired
    private Sonda sonda;

    @Test
    void elAdministradorYaExisteCuandoArrancanLosLifecyclesYAntesDeQueElServidorAcepte() {
        assertThat(sonda.eventos()).containsExactly(
                "lifecycle de fase mínima: admin presente",
                "servidor web iniciado");
        assertThat(sonda.puerto()).isPositive();
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class ConfiguracionSonda {

        @Bean
        Sonda sonda(UsuarioRepository usuarioRepository) {
            return new Sonda(usuarioRepository);
        }
    }

    static class Sonda implements SmartLifecycle, ApplicationListener<WebServerInitializedEvent> {

        private final UsuarioRepository usuarioRepository;

        private final List<String> eventos = new CopyOnWriteArrayList<>();

        private volatile boolean corriendo;

        private volatile int puerto;

        Sonda(UsuarioRepository usuarioRepository) {
            this.usuarioRepository = usuarioRepository;
        }

        @Override
        public void start() {
            boolean presente = usuarioRepository.findByEmail(EMAIL).isPresent();
            eventos.add("lifecycle de fase mínima: admin " + (presente ? "presente" : "ausente"));
            corriendo = true;
        }

        @Override
        public void stop() {
            corriendo = false;
        }

        @Override
        public boolean isRunning() {
            return corriendo;
        }

        @Override
        public int getPhase() {
            return Integer.MIN_VALUE;
        }

        @Override
        public void onApplicationEvent(WebServerInitializedEvent evento) {
            puerto = evento.getWebServer().getPort();
            eventos.add("servidor web iniciado");
        }

        List<String> eventos() {
            return List.copyOf(eventos);
        }

        int puerto() {
            return puerto;
        }
    }
}
