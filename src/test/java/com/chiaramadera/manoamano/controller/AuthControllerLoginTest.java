package com.chiaramadera.manoamano.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.emptyOrNullString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import com.jayway.jsonpath.JsonPath;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Base64;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** S2 y S3: POST /auth/login contra el contexto real y PostgreSQL con Testcontainers. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerLoginTest {

    private static final String RUTA = "/auth/login";

    private static final String PASSWORD = "secreta123";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @Value("${app.jwt.secret}")
    private String secreto;

    @Value("${app.jwt.expiration}")
    private Duration expiracion;

    @BeforeEach
    @AfterEach
    void limpiar() {
        usuarioRepository.deleteAll();
    }

    @Test
    void loginExitosoDevuelveElTokenSuExpiracionYElUsuarioSinElHash() throws Exception {
        long id = registrar("Ana", "ana@mail.com", PASSWORD);
        Instant antes = Instant.now();

        String cuerpo = login("ana@mail.com", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", aMapWithSize(4)))
                .andExpect(jsonPath("$.token").value(not(emptyOrNullString())))
                .andExpect(jsonPath("$.tipo").value("Bearer"))
                .andExpect(jsonPath("$.expiraEn").value(notNullValue()))
                .andExpect(jsonPath("$.usuario", aMapWithSize(4)))
                .andExpect(jsonPath("$.usuario.id").value(id))
                .andExpect(jsonPath("$.usuario.nombre").value("Ana"))
                .andExpect(jsonPath("$.usuario.email").value("ana@mail.com"))
                .andExpect(jsonPath("$.usuario.rol").value("USER"))
                .andExpect(jsonPath("$..password").isEmpty())
                .andExpect(jsonPath("$..passwordHash").isEmpty())
                .andReturn().getResponse().getContentAsString();
        Instant despues = Instant.now();

        String expiraEnTexto = JsonPath.read(cuerpo, "$.expiraEn");
        // ISO 8601 en UTC: termina en Z y se parsea como Instant
        assertThat(expiraEnTexto).endsWith("Z");
        Instant expiraEn = Instant.parse(expiraEnTexto);
        assertThat(expiraEn).isBetween(antes.plus(expiracion).minusSeconds(1), despues.plus(expiracion));

        // El token es HS256, firmado con JWT_SECRET, sub = id, claim rol y exp = expiraEn
        String token = JsonPath.read(cuerpo, "$.token");
        var jws = Jwts.parser()
                .verifyWith(Keys.hmacShaKeyFor(Base64.getDecoder().decode(secreto)))
                .build()
                .parseSignedClaims(token);
        assertThat(jws.getHeader().getAlgorithm()).isEqualTo("HS256");
        Claims claims = jws.getPayload();
        assertThat(claims.getSubject()).isEqualTo(String.valueOf(id));
        assertThat(claims.get("rol", String.class)).isEqualTo("USER");
        assertThat(claims.getExpiration().toInstant()).isEqualTo(expiraEn);
        assertThat(claims.getIssuedAt().toInstant())
                .isCloseTo(expiraEn.minus(expiracion), within(1, ChronoUnit.SECONDS));
    }

    @Test
    void elEmailSeNormalizaAlHacerLogin() throws Exception {
        long id = registrar("Ana", "ana@mail.com", PASSWORD);

        login("  Ana@Mail.COM ", PASSWORD)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.usuario.id").value(id))
                .andExpect(jsonPath("$.usuario.email").value("ana@mail.com"));
    }

    static Stream<Arguments> credencialesInvalidas() {
        return Stream.of(
                Arguments.of("contraseña incorrecta", "ana@mail.com", "otraClave456"),
                Arguments.of("contraseña con otras mayúsculas", "ana@mail.com", "SECRETA123"),
                Arguments.of("email inexistente", "beto@mail.com", PASSWORD),
                // Más de 72 bytes: BCrypt no puede compararla, pero no es un error del servidor
                Arguments.of("contraseña de más de 72 bytes", "ana@mail.com", "a".repeat(100) + "1"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("credencialesInvalidas")
    void credencialesInvalidasDevuelven401ConElMismoMensaje(String caso, String email, String password)
            throws Exception {
        registrar("Ana", "ana@mail.com", PASSWORD);

        login(email, password)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$", aMapWithSize(5)))
                .andExpect(jsonPath("$.status").value(401))
                .andExpect(jsonPath("$.error").value("CREDENCIALES_INVALIDAS"))
                .andExpect(jsonPath("$.mensaje").value("Email o contraseña incorrectos"))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.path").value(RUTA))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void unaPasswordDe72BytesConUnSufijoNoAutentica() throws Exception {
        // BCrypt solo mira los primeros 72 bytes: el sufijo no puede abrir la cuenta
        String exacta = "a1" + "b".repeat(70);
        registrar("Ana", "ana@mail.com", exacta);

        login("ana@mail.com", exacta).andExpect(status().isOk());
        login("ana@mail.com", exacta + "cualquier-sufijo")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("CREDENCIALES_INVALIDAS"))
                .andExpect(jsonPath("$.mensaje").value("Email o contraseña incorrectos"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    @Test
    void elLimiteDe72BytesCuentaBytesYNoCaracteresEnElLogin() throws Exception {
        // 37 caracteres y 72 bytes: la ñ ocupa dos bytes en UTF-8
        String exacta = "1a" + "ñ".repeat(35);
        registrar("Ana", "ana@mail.com", exacta);

        login("ana@mail.com", exacta).andExpect(status().isOk());
        // 38 caracteres pero 74 bytes: tiene que rechazarse por bytes, no por cantidad de caracteres
        login("ana@mail.com", exacta + "ñ")
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value("CREDENCIALES_INVALIDAS"))
                .andExpect(jsonPath("$.token").doesNotExist());
    }

    static Stream<Arguments> cuerposInvalidos() {
        return Stream.of(
                Arguments.of("email en blanco", "{\"email\": \"  \", \"password\": \"secreta123\"}", "email: "),
                Arguments.of("sin email", "{\"password\": \"secreta123\"}", "email: "),
                Arguments.of("password en blanco", "{\"email\": \"ana@mail.com\", \"password\": \"\"}", "password: "),
                Arguments.of("sin password", "{\"email\": \"ana@mail.com\"}", "password: "));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cuerposInvalidos")
    void unCuerpoInvalidoDevuelve400DatosInvalidos(String caso, String json, String campo) throws Exception {
        registrar("Ana", "ana@mail.com", PASSWORD);

        enviar(json)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value(containsString(campo)))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.path").value(RUTA));
    }

    @Test
    void unTokenInvalidoNoImpideHacerLogin() throws Exception {
        registrar("Ana", "ana@mail.com", PASSWORD);

        // Las rutas públicas ignoran un Authorization inválido en lugar de responder 401
        mockMvc.perform(post(RUTA)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer eyJhbGciOiJIUzI1NiJ9.eyJzdWIiOiIxIn0.firma-falsa")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(cuerpoLogin("ana@mail.com", PASSWORD)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.tipo").value("Bearer"));
    }

    private long registrar(String nombre, String email, String password) throws Exception {
        String cuerpo = mockMvc.perform(post("/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"%s\", \"email\": \"%s\", \"password\": \"%s\"}"
                                .formatted(nombre, email, password)))
                .andExpect(status().isCreated())
                .andReturn().getResponse().getContentAsString();
        return ((Number) JsonPath.read(cuerpo, "$.id")).longValue();
    }

    private ResultActions login(String email, String password) throws Exception {
        return enviar(cuerpoLogin(email, password));
    }

    private static String cuerpoLogin(String email, String password) {
        return "{\"email\": \"%s\", \"password\": \"%s\"}".formatted(email, password);
    }

    private ResultActions enviar(String json) throws Exception {
        return mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
