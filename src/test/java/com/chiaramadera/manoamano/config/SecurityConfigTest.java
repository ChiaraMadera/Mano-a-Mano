package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Test
    void laDocumentacionOpenApiEsPublica() throws Exception {
        mockMvc.perform(get("/v3/api-docs")).andExpect(status().isOk());
    }

    @Test
    void swaggerUiEsPublico() throws Exception {
        mockMvc.perform(get("/swagger-ui/index.html")).andExpect(status().isOk());
    }

    @Test
    void lasRutasDeAuthNoPidenToken() throws Exception {
        mockMvc.perform(get("/auth/inexistente"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RECURSO_NO_ENCONTRADO"));
    }

    @Test
    void elRestoDeLasRutasPideToken() throws Exception {
        mockMvc.perform(get("/grupos")).andExpect(status().isUnauthorized());
    }

    @Test
    void csrfEstaDeshabilitado() throws Exception {
        // Con CSRF activo, un POST sin token se rechaza con 403 antes de llegar al dispatcher
        mockMvc.perform(post("/auth/inexistente"))
                .andExpect(status().isNotFound());
    }

    @Test
    void laSesionEsSinEstado() throws Exception {
        // Sin STATELESS, el 401 guardaría la request en la sesión para reintentarla después del login
        MvcResult resultado = mockMvc.perform(get("/grupos"))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andReturn();

        assertThat(resultado.getRequest().getSession(false)).isNull();
    }

    @Test
    void lasContrasenasSeHasheanConBCrypt() {
        String hash = passwordEncoder.encode("secreta123");
        assertThat(hash).startsWith("$2");
        assertThat(passwordEncoder.matches("secreta123", hash)).isTrue();
    }
}
