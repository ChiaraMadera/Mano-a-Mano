package com.chiaramadera.manoamano.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import java.sql.SQLException;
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

/** S5 y S8(a): alta del administrador inicial. */
@ExtendWith(MockitoExtension.class)
class AdministradorInicialServiceTest {

    private static final String EMAIL = "admin@mail.com";

    private static final String PASSWORD = "Admin1234";

    @Mock
    private UsuarioRepository usuarioRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    private AdministradorInicialService servicio;

    @BeforeEach
    void setUp() {
        servicio = new AdministradorInicialService(usuarioRepository, passwordEncoder);
    }

    @Test
    void siNoExisteLoCreaConRolAdminNombreAdministradorYLaPasswordHasheada() {
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        boolean creado = servicio.crearSiNoExiste(" Admin@Mail.com ", PASSWORD);

        assertThat(creado).isTrue();
        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(guardado.capture());
        assertThat(guardado.getValue().getNombre()).isEqualTo("Administrador");
        assertThat(guardado.getValue().getEmail()).isEqualTo(EMAIL);
        assertThat(guardado.getValue().getPasswordHash()).isEqualTo("hash");
        assertThat(guardado.getValue().getRol()).isEqualTo(Rol.ADMIN);
    }

    @Test
    void siYaExisteComoAdminNoHasheaNiGuarda() {
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario(Rol.ADMIN)));

        boolean creado = servicio.crearSiNoExiste("ADMIN@mail.com", PASSWORD);

        assertThat(creado).isFalse();
        verify(passwordEncoder, never()).encode(anyString());
        verify(usuarioRepository, never()).saveAndFlush(any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void siYaExisteComoUserFallaConUnMensajeQueExplicaQueCorregirYNoLaModifica() {
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.of(usuario(Rol.USER)));

        assertThatThrownBy(() -> servicio.crearSiNoExiste(EMAIL, PASSWORD))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(mensajeCuentaNoAdmin())
                .message().doesNotContain(PASSWORD);
        verify(passwordEncoder, never()).encode(anyString());
        verify(usuarioRepository, never()).saveAndFlush(any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void siOtraInstanciaLoCreoComoAdminAlMismoTiempoVuelveALeerYLoTrataComoExistente() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(usuario(Rol.ADMIN)));
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(duplicado());

        boolean creado = servicio.crearSiNoExiste(EMAIL, PASSWORD);

        assertThat(creado).isFalse();
        verify(usuarioRepository, times(2)).findByEmail(EMAIL);
    }

    @Test
    void siEnLaCarreraSeRegistroUnUserConEseEmailVuelveALeerYFalla() {
        when(usuarioRepository.findByEmail(EMAIL))
                .thenReturn(Optional.empty())
                .thenReturn(Optional.of(usuario(Rol.USER)));
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(duplicado());

        assertThatThrownBy(() -> servicio.crearSiNoExiste(EMAIL, PASSWORD))
                .isInstanceOf(IllegalStateException.class)
                .hasMessage(mensajeCuentaNoAdmin());
        verify(usuarioRepository, times(2)).findByEmail(EMAIL);
    }

    @Test
    void siDespuesDeLaCarreraNoLaEncuentraPropagaLaViolacionOriginal() {
        DataIntegrityViolationException duplicado = duplicado();
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(duplicado);

        assertThatThrownBy(() -> servicio.crearSiNoExiste(EMAIL, PASSWORD)).isSameAs(duplicado);
    }

    @Test
    void otraViolacionDeIntegridadNoSeConfundeConElAdminExistente() {
        DataIntegrityViolationException otra = new DataIntegrityViolationException("rol inválido",
                new ConstraintViolationException("check", new SQLException("23514"), "ck_usuario_rol"));
        when(usuarioRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(passwordEncoder.encode(PASSWORD)).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(otra);

        assertThatThrownBy(() -> servicio.crearSiNoExiste(EMAIL, PASSWORD)).isSameAs(otra);
        verify(usuarioRepository, times(1)).findByEmail(EMAIL);
    }

    private static String mensajeCuentaNoAdmin() {
        return "No se puede crear el administrador inicial: ya existe una cuenta con ADMIN_EMAIL (app.admin.email) "
                + EMAIL + " y rol USER. Usá otro ADMIN_EMAIL o corregí esa cuenta.";
    }

    private static Usuario usuario(Rol rol) {
        return new Usuario("Ana", EMAIL, "hash-existente", rol);
    }

    private static DataIntegrityViolationException duplicado() {
        return new DataIntegrityViolationException("duplicado",
                new ConstraintViolationException("duplicate key", new SQLException("23505"), "uk_usuario_email"));
    }
}
