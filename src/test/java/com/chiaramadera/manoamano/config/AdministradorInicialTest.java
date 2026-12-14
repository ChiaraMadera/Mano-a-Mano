package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.MethodOrderer;
import org.junit.jupiter.api.Order;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.junit.jupiter.api.TestMethodOrder;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.TestPropertySource;

/**
 * S5 y S8(a) (D05, D12): el administrador inicial se crea al arrancar contra PostgreSQL con Testcontainers.
 * Los tests 3 a 5 vuelven a invocar el callback de arranque ({@code afterSingletonsInstantiated}).
 * Las propiedades propias fuerzan un contexto (y una base) nuevos, así el primer test ve el
 * estado que dejó el arranque.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
@TestPropertySource(properties = {
    "app.admin.email= Admin@Prueba.LOCAL ",
    "app.admin.password=AdminInicial123"
})
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class AdministradorInicialTest {

    private static final String EMAIL = "admin@prueba.local";

    private static final String PASSWORD = "AdminInicial123";

    @Autowired
    private org.springframework.test.web.servlet.MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private AdministradorInicial administradorInicial;

    @AfterAll
    void limpiar() {
        usuarioRepository.deleteAll();
    }

    @Test
    @Order(1)
    void alArrancarSeCreaElAdministradorConElEmailNormalizado() {
        assertThat(usuarioRepository.count()).isEqualTo(1);
        Usuario admin = usuarioRepository.findByEmail(EMAIL).orElseThrow();
        assertThat(admin.getNombre()).isEqualTo("Administrador");
        assertThat(admin.getEmail()).isEqualTo(EMAIL);
        assertThat(admin.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(admin.getCreadoEn()).isNotNull();
        assertThat(admin.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD);
        assertThat(passwordEncoder.matches(PASSWORD, admin.getPasswordHash())).isTrue();
    }

    @Test
    @Order(2)
    void elAdministradorPuedeHacerLoginYPasaLaAutorizacionDeAdmin() throws Exception {
        String cuerpo = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"Admin@Prueba.local\", \"password\": \"%s\"}".formatted(PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value(not(emptyOrNullString())))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.usuario.nombre").value("Administrador"))
                .andExpect(jsonPath("$.usuario.email").value(EMAIL))
                .andExpect(jsonPath("$.usuario.rol").value("ADMIN"))
                .andReturn().getResponse().getContentAsString();
        String token = JsonPath.read(cuerpo, "$.token");

        // Todavía no hay controller de competencias: pasa la autorización y responde 404, no 401 ni 403
        mockMvc.perform(get("/admin/competencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RECURSO_NO_ENCONTRADO"));
    }

    @Test
    @Order(3)
    void volverACorrerConElAdministradorExistenteNoLoModifica() {
        Usuario antes = usuarioRepository.findByEmail(EMAIL).orElseThrow();

        administradorInicial.afterSingletonsInstantiated();

        assertThat(usuarioRepository.count()).isEqualTo(1);
        Usuario despues = usuarioRepository.findByEmail(EMAIL).orElseThrow();
        assertThat(despues.getId()).isEqualTo(antes.getId());
        assertThat(despues.getPasswordHash()).isEqualTo(antes.getPasswordHash());
        assertThat(despues.getRol()).isEqualTo(Rol.ADMIN);
    }

    @Test
    @Order(4)
    void unUsuarioUserConEseEmailImpideElArranqueYNoSeToca() {
        usuarioRepository.deleteAll();
        Usuario existente = usuarioRepository.save(
                new Usuario("Ana", EMAIL, passwordEncoder.encode("OtraClave999"), Rol.USER));

        assertThatThrownBy(administradorInicial::afterSingletonsInstantiated)
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("ya existe una cuenta con ADMIN_EMAIL")
                .hasMessageContaining("rol USER")
                .hasMessageContaining("Usá otro ADMIN_EMAIL o corregí esa cuenta")
                .message().doesNotContain(PASSWORD);

        assertThat(usuarioRepository.count()).isEqualTo(1);
        Usuario actual = usuarioRepository.findById(existente.getId()).orElseThrow();
        assertThat(actual.getNombre()).isEqualTo("Ana");
        assertThat(actual.getRol()).isEqualTo(Rol.USER);
        assertThat(actual.getPasswordHash()).isEqualTo(existente.getPasswordHash());
        assertThat(passwordEncoder.matches("OtraClave999", actual.getPasswordHash())).isTrue();
        assertThat(passwordEncoder.matches(PASSWORD, actual.getPasswordHash())).isFalse();
    }

    @Test
    @Order(5)
    void siNoExisteVuelveACrearlo() {
        usuarioRepository.deleteAll();

        administradorInicial.afterSingletonsInstantiated();

        Usuario admin = usuarioRepository.findByEmail(EMAIL).orElseThrow();
        assertThat(admin.getRol()).isEqualTo(Rol.ADMIN);
        assertThat(passwordEncoder.matches(PASSWORD, admin.getPasswordHash())).isTrue();
    }
}
