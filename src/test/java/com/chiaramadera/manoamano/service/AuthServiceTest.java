package com.chiaramadera.manoamano.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;

import com.chiaramadera.manoamano.dto.LoginRequest;
import com.chiaramadera.manoamano.dto.LoginResponse;
import com.chiaramadera.manoamano.dto.RegistroRequest;
import com.chiaramadera.manoamano.dto.UsuarioResponse;
import com.chiaramadera.manoamano.exception.ErrorNegocio;
import com.chiaramadera.manoamano.exception.NegocioException;
import com.chiaramadera.manoamano.mapper.UsuarioMapper;
import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import com.chiaramadera.manoamano.security.JwtService;
import com.chiaramadera.manoamano.security.TokenEmitido;
import java.sql.SQLException;
import java.time.Instant;
import java.util.Optional;
import org.hibernate.exception.ConstraintViolationException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;

@ExtendWith(MockitoExtension.class)
class AuthServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private JwtService jwtService;

    private AuthService authService;

    @BeforeEach
    void setUp() {
        // El constructor calcula el hash ficticio (S7 b)
        lenient().when(passwordEncoder.encode(anyString())).thenReturn("hash-ficticio");
        authService = new AuthService(usuarioRepository, passwordEncoder, new UsuarioMapper(), jwtService);
    }

    @Test
    void unaPasswordDeMasDe72BytesNoLlegaABcryptConUsuarioExistente() {
        Usuario usuario = new Usuario("Ana", "ana@mail.com", "hash", Rol.USER);
        lenient().when(usuarioRepository.findByEmail("ana@mail.com")).thenReturn(Optional.of(usuario));
        String enorme = "a1" + "x".repeat(100_000);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> authService.login(new LoginRequest("ana@mail.com", enorme)))
                .isInstanceOf(NegocioException.class)
                .hasMessage("Email o contraseña incorrectos");
        // Nunca compara la contraseña enorme; una sola comparación ficticia iguala los tiempos
        verify(passwordEncoder, never()).matches(enorme, "hash");
        verify(passwordEncoder, never()).matches(org.mockito.ArgumentMatchers.eq(enorme), anyString());
        verify(passwordEncoder, times(1)).matches(anyString(), org.mockito.ArgumentMatchers.eq("hash-ficticio"));
    }

    @Test
    void unaPasswordDeMasDe72BytesNoLlegaABcryptConEmailInexistente() {
        lenient().when(usuarioRepository.findByEmail("beto@mail.com")).thenReturn(Optional.empty());
        String enorme = "a1" + "x".repeat(100_000);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> authService.login(new LoginRequest("beto@mail.com", enorme)))
                .isInstanceOf(NegocioException.class)
                .hasMessage("Email o contraseña incorrectos");
        verify(passwordEncoder, never()).matches(org.mockito.ArgumentMatchers.eq(enorme), anyString());
        verify(passwordEncoder, times(1)).matches(anyString(), org.mockito.ArgumentMatchers.eq("hash-ficticio"));
    }

    @Test
    void unaPasswordDeMasDe72BytesSeRechazaAntesDeConsultarElRepositorio() {
        // 38 caracteres y 74 bytes: pasa por el conteo de bytes, no por el atajo de longitud
        String larga = "a1" + "ñ".repeat(36);

        org.assertj.core.api.Assertions.assertThatThrownBy(
                        () -> authService.login(new LoginRequest("ana@mail.com", larga)))
                .isInstanceOf(NegocioException.class)
                .hasMessage("Email o contraseña incorrectos");
        verify(usuarioRepository, never()).findByEmail(anyString());
    }

    @Test
    void loginConCredencialesValidasEmiteElTokenConElIdYElRol() {
        Usuario usuario = new Usuario("Ana", "ana@mail.com", "hash", Rol.ADMIN);
        Instant expiraEn = Instant.parse("2026-12-09T17:30:00Z");
        when(usuarioRepository.findByEmail("ana@mail.com")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("secreta123", "hash")).thenReturn(true);
        when(jwtService.emitir(null, Rol.ADMIN)).thenReturn(new TokenEmitido("token", expiraEn));

        LoginResponse respuesta = authService.login(new LoginRequest(" Ana@Mail.com ", "secreta123"));

        assertThat(respuesta).isEqualTo(new LoginResponse("token", "Bearer", expiraEn,
                new UsuarioResponse(null, "Ana", "ana@mail.com", Rol.ADMIN)));
    }

    @Test
    void loginConPasswordIncorrectaLanzaCredencialesInvalidasSinEmitirToken() {
        Usuario usuario = new Usuario("Ana", "ana@mail.com", "hash", Rol.USER);
        when(usuarioRepository.findByEmail("ana@mail.com")).thenReturn(Optional.of(usuario));
        when(passwordEncoder.matches("otraClave456", "hash")).thenReturn(false);

        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@mail.com", "otraClave456")))
                .isInstanceOf(NegocioException.class)
                .hasMessage("Email o contraseña incorrectos")
                .extracting(ex -> ((NegocioException) ex).getError())
                .isEqualTo(ErrorNegocio.CREDENCIALES_INVALIDAS);

        verify(jwtService, never()).emitir(any(), any());
    }

    @Test
    void elHashFicticioSeCalculaUnaSolaVezAlConstruirElServicio() {
        // Sin ningún login: el hash ya se calculó en el constructor
        verify(passwordEncoder).encode(anyString());
        verifyNoMoreInteractions(passwordEncoder);
    }

    @Test
    void elPrimerLoginConEmailInexistenteSoloComparaYNoCalculaElHash() {
        when(usuarioRepository.findByEmail("beto@mail.com")).thenReturn(Optional.empty());
        clearInvocations(passwordEncoder);

        for (int intento = 0; intento < 2; intento++) {
            assertThatThrownBy(() -> authService.login(new LoginRequest("beto@mail.com", "secreta123")))
                    .isInstanceOf(NegocioException.class);
        }

        verify(passwordEncoder, times(2)).matches("secreta123", "hash-ficticio");
        verifyNoMoreInteractions(passwordEncoder);
    }

    @Test
    void loginConEmailInexistenteComparaContraUnHashFicticioYLanzaElMismoError() {
        when(usuarioRepository.findByEmail("beto@mail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> authService.login(new LoginRequest("beto@mail.com", "secreta123")))
                .isInstanceOf(NegocioException.class)
                .hasMessage("Email o contraseña incorrectos")
                .extracting(ex -> ((NegocioException) ex).getError())
                .isEqualTo(ErrorNegocio.CREDENCIALES_INVALIDAS);

        // Mismo costo que con un email existente: una comparación BCrypt
        verify(passwordEncoder).matches("secreta123", "hash-ficticio");
        verify(jwtService, never()).emitir(any(), any());
    }

    @Test
    void registraConElEmailNormalizadoLaPasswordHasheadaYRolUser() {
        when(usuarioRepository.existsByEmail("ana@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("secreta123")).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        UsuarioResponse respuesta = authService.registrar(new RegistroRequest("Ana", " Ana@Mail.com ", "secreta123"));

        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(guardado.capture());
        assertThat(guardado.getValue().getEmail()).isEqualTo("ana@mail.com");
        assertThat(guardado.getValue().getPasswordHash()).isEqualTo("hash");
        assertThat(guardado.getValue().getRol()).isEqualTo(Rol.USER);
        assertThat(respuesta).isEqualTo(new UsuarioResponse(null, "Ana", "ana@mail.com", Rol.USER));
    }

    @Test
    void unEmailExistenteLanzaEmailDuplicadoSinHashearNiGuardar() {
        when(usuarioRepository.existsByEmail("ana@mail.com")).thenReturn(true);

        assertThatThrownBy(() -> authService.registrar(new RegistroRequest("Ana", "ANA@mail.com", "secreta123")))
                .isInstanceOf(NegocioException.class)
                .hasMessage("El email ya está registrado")
                .extracting(ex -> ((NegocioException) ex).getError())
                .isEqualTo(ErrorNegocio.EMAIL_DUPLICADO);

        verify(passwordEncoder, never()).encode("secreta123");
        verify(usuarioRepository, never()).saveAndFlush(any());
    }

    @Test
    void laViolacionDeUkUsuarioEmailAlGuardarLanzaEmailDuplicado() {
        DataIntegrityViolationException duplicado = new DataIntegrityViolationException("duplicado",
                new ConstraintViolationException("duplicate key", new SQLException("23505"), "uk_usuario_email"));
        when(usuarioRepository.existsByEmail("ana@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("secreta123")).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(duplicado);

        assertThatThrownBy(() -> authService.registrar(new RegistroRequest("Ana", "ana@mail.com", "secreta123")))
                .isInstanceOf(NegocioException.class)
                .hasMessage("El email ya está registrado")
                .hasCause(duplicado)
                .extracting(ex -> ((NegocioException) ex).getError())
                .isEqualTo(ErrorNegocio.EMAIL_DUPLICADO);
    }

    @Test
    void otraViolacionDeIntegridadNoSeConfundeConElEmailDuplicado() {
        DataIntegrityViolationException otra = new DataIntegrityViolationException("rol inválido",
                new ConstraintViolationException("check", new SQLException("23514"), "ck_usuario_rol"));
        when(usuarioRepository.existsByEmail("ana@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("secreta123")).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(otra);

        assertThatThrownBy(() -> authService.registrar(new RegistroRequest("Ana", "ana@mail.com", "secreta123")))
                .isSameAs(otra);
    }
}
