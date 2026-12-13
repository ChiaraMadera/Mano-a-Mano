package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.stream.Stream;
import javax.crypto.SecretKey;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.ResultActions;

/** S4: filtro JWT, reglas de autorización y errores 401/403 en formato ApiError. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class SecurityConfigTest {

    private static final String PASSWORD = "secreta123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @BeforeEach
    @AfterEach
    void limpiar() {
        usuarioRepository.deleteAll();
    }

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
    void elRegistroNoPideTokenNiLoBloqueaUnTokenInvalido() throws Exception {
        mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Ana\", \"email\": \"ana@mail.com\", \"password\": \"secreta123\"}"))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/auth/register")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer basura")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"Beto\", \"email\": \"beto@mail.com\", \"password\": \"secreta123\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void laDocumentacionOpenApiIgnoraUnTokenInvalido() throws Exception {
        mockMvc.perform(get("/v3/api-docs").header(HttpHeaders.AUTHORIZATION, "Bearer basura"))
                .andExpect(status().isOk());
    }

    @Test
    void sinTokenUnaRutaProtegidaDevuelve401NoAutenticado() throws Exception {
        assertApiError(mockMvc.perform(get("/grupos")), 401, "NO_AUTENTICADO",
                "Falta el token de autenticación", "/grupos");
    }

    @Test
    void unAuthorizationQueNoEsBearerCuentaComoSinToken() throws Exception {
        assertApiError(mockMvc.perform(get("/grupos").header(HttpHeaders.AUTHORIZATION, "Basic YW5hOnNlY3JldGE=")),
                401, "NO_AUTENTICADO", "Falta el token de autenticación", "/grupos");
    }

    static Stream<Arguments> tokensInvalidos() {
        SecretKey clave = claveDePrueba();
        SecretKey otraClave = Keys.hmacShaKeyFor(
                "otro-secreto-distinto-para-firmar-tokens-ajenos".getBytes(StandardCharsets.UTF_8));
        Instant ahora = Instant.now();
        return Stream.of(
                Arguments.of("basura", "basura"),
                Arguments.of("vacío", ""),
                Arguments.of("expirado", Jwts.builder().subject("1").claim("rol", "USER")
                        .issuedAt(Date.from(ahora.minusSeconds(7200)))
                        .expiration(Date.from(ahora.minusSeconds(60)))
                        .signWith(clave).compact()),
                Arguments.of("firmado con otra clave", Jwts.builder().subject("1").claim("rol", "USER")
                        .expiration(Date.from(ahora.plusSeconds(3600)))
                        .signWith(otraClave).compact()),
                Arguments.of("sin firma", Jwts.builder().subject("1").claim("rol", "USER")
                        .expiration(Date.from(ahora.plusSeconds(3600))).compact()),
                Arguments.of("sub no numérico", Jwts.builder().subject("ana").claim("rol", "USER")
                        .expiration(Date.from(ahora.plusSeconds(3600)))
                        .signWith(clave).compact()),
                Arguments.of("rol inexistente", Jwts.builder().subject("1").claim("rol", "SUPER")
                        .expiration(Date.from(ahora.plusSeconds(3600)))
                        .signWith(clave).compact()),
                Arguments.of("sin expiración", Jwts.builder().subject("1").claim("rol", "USER")
                        .signWith(clave).compact()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tokensInvalidos")
    void unTokenInvalidoEnUnaRutaProtegidaDevuelve401TokenInvalido(String caso, String token) throws Exception {
        assertApiError(mockMvc.perform(get("/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)),
                401, "TOKEN_INVALIDO", "El token es inválido o expiró", "/grupos");
    }

    @Test
    void unTokenValidoPasaElFiltro() throws Exception {
        String token = loginComo("ana@mail.com", Rol.USER);

        // Todavía no hay controller de grupos: llega al dispatcher y responde 404
        mockMvc.perform(get("/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RECURSO_NO_ENCONTRADO"))
                .andExpect(jsonPath("$.path").value("/grupos"));
    }

    @Test
    void unUserEnAdminRecibe403AccesoDenegado() throws Exception {
        String token = loginComo("ana@mail.com", Rol.USER);

        assertApiError(mockMvc.perform(get("/admin/competencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token)),
                403, "ACCESO_DENEGADO", "No tenés permiso para realizar esta acción", "/admin/competencias");
    }

    @Test
    void unAdminEnAdminPasaLaAutorizacion() throws Exception {
        String token = loginComo("admin@mail.com", Rol.ADMIN);

        mockMvc.perform(get("/admin/competencias").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("RECURSO_NO_ENCONTRADO"));
    }

    @Test
    void sinTokenAdminDevuelve401NoAutenticado() throws Exception {
        assertApiError(mockMvc.perform(get("/admin/competencias")), 401, "NO_AUTENTICADO",
                "Falta el token de autenticación", "/admin/competencias");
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
    void unTokenValidoNoCreaSesion() throws Exception {
        String token = loginComo("ana@mail.com", Rol.USER);

        MvcResult resultado = mockMvc.perform(get("/grupos").header(HttpHeaders.AUTHORIZATION, "Bearer " + token))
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

    private void assertApiError(ResultActions resultado, int status, String error, String mensaje, String path)
            throws Exception {
        String cuerpo = resultado
                .andExpect(status().is(status))
                .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$", aMapWithSize(5)))
                .andExpect(jsonPath("$.status").value(status))
                .andExpect(jsonPath("$.error").value(error))
                .andExpect(jsonPath("$.mensaje").value(mensaje))
                .andExpect(jsonPath("$.path").value(path))
                .andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8);
        // Mismo formato de timestamp que el resto de los errores: instante ISO 8601 en UTC
        String timestamp = JsonPath.read(cuerpo, "$.timestamp");
        assertThat(timestamp).endsWith("Z");
        assertThat(Instant.parse(timestamp)).isBetween(Instant.now().minusSeconds(60), Instant.now());
    }

    /** Crea el usuario con el rol pedido directamente en la base y hace login por HTTP. */
    private String loginComo(String email, Rol rol) throws Exception {
        usuarioRepository.save(new Usuario("Prueba", email, passwordEncoder.encode(PASSWORD), rol));
        String cuerpo = mockMvc.perform(post("/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, PASSWORD)))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        return JsonPath.read(cuerpo, "$.token");
    }

    private static SecretKey claveDePrueba() {
        // Mismo secreto que src/test/resources/application.properties
        return Keys.hmacShaKeyFor(Base64.getDecoder()
                .decode("c2VjcmV0by1kZS1wcnVlYmEtc29sby1wYXJhLXRlc3RzLW1hbm8tYS1tYW5v"));
    }
}
