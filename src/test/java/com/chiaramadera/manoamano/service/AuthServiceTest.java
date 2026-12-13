package com.chiaramadera.manoamano.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chiaramadera.manoamano.dto.RegistroRequest;
import com.chiaramadera.manoamano.dto.UsuarioResponse;
import com.chiaramadera.manoamano.exception.ErrorNegocio;
import com.chiaramadera.manoamano.exception.NegocioException;
import com.chiaramadera.manoamano.mapper.UsuarioMapper;
import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import java.sql.SQLException;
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

    private AuthService authService;

    @BeforeEach
    void setUp() {
        authService = new AuthService(usuarioRepository, passwordEncoder, new UsuarioMapper());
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

        verify(passwordEncoder, never()).encode(anyString());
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
