package com.chiaramadera.manoamano.controller;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.aMapWithSize;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.notNullValue;
import static org.mockito.Mockito.doReturn;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import java.util.List;
import java.util.stream.Stream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;

/** S1 (HU01): POST /auth/register contra el contexto real y PostgreSQL con Testcontainers. */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@AutoConfigureMockMvc
class AuthControllerRegistroTest {

    private static final String RUTA = "/auth/register";

    private static final String PASSWORD_VALIDA = "secreta123";

    /** U+1F600, fuera del plano básico: 1 code point pero 2 unidades UTF-16. */
    private static final String EMOJI = "\uD83D\uDE00";

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    // Espía sin cambios de comportamiento salvo en el test del duplicado simultáneo
    @MockitoSpyBean
    private UsuarioRepository usuarioRepository;

    @BeforeEach
    @AfterEach
    void limpiar() {
        usuarioRepository.deleteAll();
    }

    @Test
    void registroExitosoDevuelve201ConElUsuarioSinElHash() throws Exception {
        registrar("Ana", "ana@mail.com", PASSWORD_VALIDA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$", aMapWithSize(4)))
                .andExpect(jsonPath("$.id").value(notNullValue()))
                .andExpect(jsonPath("$.nombre").value("Ana"))
                .andExpect(jsonPath("$.email").value("ana@mail.com"))
                .andExpect(jsonPath("$.rol").value("USER"))
                .andExpect(jsonPath("$.password").doesNotExist())
                .andExpect(jsonPath("$.passwordHash").doesNotExist());

        assertThat(usuarioRepository.count()).isEqualTo(1);
        Usuario guardado = usuarioRepository.findByEmail("ana@mail.com").orElseThrow();
        assertThat(guardado.getNombre()).isEqualTo("Ana");
        assertThat(guardado.getRol()).isEqualTo(Rol.USER);
        assertThat(guardado.getCreadoEn()).isNotNull();
        assertThat(guardado.getPasswordHash()).startsWith("$2").isNotEqualTo(PASSWORD_VALIDA);
        assertThat(passwordEncoder.matches(PASSWORD_VALIDA, guardado.getPasswordHash())).isTrue();
    }

    @Test
    void emailRepetidoDevuelve409YNoModificaAlUsuarioExistente() throws Exception {
        Usuario existente = crearUsuario("Ana", "ana@mail.com");

        registrar("Otra Ana", "ana@mail.com", "otraClave456")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("EMAIL_DUPLICADO"))
                .andExpect(jsonPath("$.mensaje").value("El email ya está registrado"))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.path").value("/auth/register"));

        assertSinCambios(existente);
    }

    @Test
    void elEmailRepetidoSeDetectaSinImportarMayusculasNiEspacios() throws Exception {
        Usuario existente = crearUsuario("Ana", "ana@mail.com");

        registrar("Otra Ana", " Ana@Mail.com ", "otraClave456")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.error").value("EMAIL_DUPLICADO"))
                .andExpect(jsonPath("$.mensaje").value("El email ya está registrado"));

        assertSinCambios(existente);
    }

    @Test
    void elEmailSeGuardaYSeDevuelveNormalizado() throws Exception {
        registrar("Beto", " Beto@Mail.com ", PASSWORD_VALIDA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.email").value("beto@mail.com"));

        assertThat(usuarioRepository.count()).isEqualTo(1);
        assertThat(usuarioRepository.findByEmail("beto@mail.com")).isPresent();
    }

    @Test
    void unDuplicadoSimultaneoQueLlegaPorLaConstraintDevuelve409() throws Exception {
        Usuario existente = crearUsuario("Ana", "ana@mail.com");
        // Simula otro pedido que guardó el email entre la verificación y el INSERT
        doReturn(false).when(usuarioRepository).existsByEmail("ana@mail.com");

        registrar("Otra Ana", "ana@mail.com", "otraClave456")
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("EMAIL_DUPLICADO"))
                .andExpect(jsonPath("$.mensaje").value("El email ya está registrado"))
                .andExpect(jsonPath("$.path").value("/auth/register"));

        assertSinCambios(existente);
    }

    @ParameterizedTest
    @ValueSource(strings = {"abcdefg1", "1234567a"})
    void unaPasswordDeExactamente8ConLetraYNumeroEsValida(String password) throws Exception {
        registrar("Ana", "ana@mail.com", password).andExpect(status().isCreated());

        Usuario guardado = usuarioRepository.findByEmail("ana@mail.com").orElseThrow();
        assertThat(passwordEncoder.matches(password, guardado.getPasswordHash())).isTrue();
    }

    @Test
    void unaPasswordDe8CodePointsConEmojiEsValida() throws Exception {
        String password = "abc123" + EMOJI + EMOJI;

        registrar("Ana", "ana@mail.com", password).andExpect(status().isCreated());

        Usuario guardado = usuarioRepository.findByEmail("ana@mail.com").orElseThrow();
        assertThat(passwordEncoder.matches(password, guardado.getPasswordHash())).isTrue();
    }

    @Test
    void unaPasswordDe72CaracteresEsValida() throws Exception {
        String password = "a".repeat(71) + "1";

        registrar("Ana", "ana@mail.com", password).andExpect(status().isCreated());

        Usuario guardado = usuarioRepository.findByEmail("ana@mail.com").orElseThrow();
        assertThat(passwordEncoder.matches(password, guardado.getPasswordHash())).isTrue();
    }

    static Stream<Arguments> passwordsInvalidas() {
        return Stream.of(
                Arguments.of("7 caracteres con letra y número", "abcdef1"),
                Arguments.of("8 caracteres solo letras", "abcdefgh"),
                Arguments.of("8 caracteres solo números", "12345678"),
                Arguments.of("73 caracteres", "a".repeat(72) + "1"),
                // 37 caracteres pero 73 bytes en UTF-8: BCrypt solo admite 72 bytes
                Arguments.of("más de 72 bytes", "ñ".repeat(36) + "1"),
                // R3-001: 5 caracteres visibles que con @Size (unidades UTF-16) contaban 8
                Arguments.of("5 caracteres con 3 emoji", "a1" + EMOJI + EMOJI + EMOJI),
                Arguments.of("vacía", ""));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("passwordsInvalidas")
    void unaPasswordInvalidaDevuelve400YNoGuardaNada(String caso, String password) throws Exception {
        registrar("Ana", "ana@mail.com", password)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value(containsString("password")))
                .andExpect(jsonPath("$.path").value("/auth/register"));

        assertThat(usuarioRepository.count()).isZero();
    }

    @Test
    void sinPasswordDevuelve400YNoGuardaNada() throws Exception {
        enviar("{\"nombre\": \"Ana\", \"email\": \"ana@mail.com\"}")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value(containsString("password")));

        assertThat(usuarioRepository.count()).isZero();
    }

    static Stream<Arguments> otrosDatosInvalidos() {
        String email256 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "b".repeat(63) + "." + "c".repeat(63);
        return Stream.of(
                Arguments.of("nombre en blanco", "   ", "ana@mail.com", "nombre"),
                Arguments.of("nombre de 101 caracteres", "a".repeat(101), "ana@mail.com", "nombre"),
                Arguments.of("email con formato inválido", "Ana", "ana-sin-arroba", "email"),
                Arguments.of("email en blanco", "Ana", " ", "email"),
                Arguments.of("email de 256 caracteres", "Ana", email256, "email"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("otrosDatosInvalidos")
    void otrosDatosInvalidosDevuelven400YNoGuardanNada(String caso, String nombre, String email, String campo)
            throws Exception {
        registrar(nombre, email, PASSWORD_VALIDA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value(containsString(campo + ": ")))
                .andExpect(jsonPath("$.path").value("/auth/register"));

        assertThat(usuarioRepository.count()).isZero();
    }

    @Test
    void losLimitesDeNombreYEmailSonInclusivos() throws Exception {
        String nombre100 = "a".repeat(100);
        String email255 = "a".repeat(64) + "@" + "b".repeat(63) + "." + "b".repeat(63) + "." + "c".repeat(62);

        registrar(nombre100, email255, PASSWORD_VALIDA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.nombre").value(nombre100))
                .andExpect(jsonPath("$.email").value(email255));

        assertThat(usuarioRepository.count()).isEqualTo(1);
    }

    private Usuario crearUsuario(String nombre, String email) {
        return usuarioRepository.save(new Usuario(nombre, email, passwordEncoder.encode(PASSWORD_VALIDA), Rol.USER));
    }

    private void assertSinCambios(Usuario existente) {
        assertThat(usuarioRepository.count()).isEqualTo(1);
        Usuario actual = usuarioRepository.findById(existente.getId()).orElseThrow();
        assertThat(List.of(actual.getNombre(), actual.getEmail(), actual.getPasswordHash(), actual.getRol()))
                .containsExactly(existente.getNombre(), existente.getEmail(), existente.getPasswordHash(),
                        existente.getRol());
    }

    private ResultActions registrar(String nombre, String email, String password) throws Exception {
        return enviar("{\"nombre\": \"%s\", \"email\": \"%s\", \"password\": \"%s\"}"
                .formatted(nombre, email, password));
    }

    private ResultActions enviar(String json) throws Exception {
        return mockMvc.perform(post(RUTA).contentType(MediaType.APPLICATION_JSON).content(json));
    }
}
