package com.chiaramadera.manoamano.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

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

/** S5: alta del administrador inicial. */
@ExtendWith(MockitoExtension.class)
class AdministradorInicialServiceTest {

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
        when(usuarioRepository.existsByEmail("admin@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("Admin1234")).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenAnswer(invocacion -> invocacion.getArgument(0));

        boolean creado = servicio.crearSiNoExiste(" Admin@Mail.com ", "Admin1234");

        assertThat(creado).isTrue();
        ArgumentCaptor<Usuario> guardado = ArgumentCaptor.forClass(Usuario.class);
        verify(usuarioRepository).saveAndFlush(guardado.capture());
        assertThat(guardado.getValue().getNombre()).isEqualTo("Administrador");
        assertThat(guardado.getValue().getEmail()).isEqualTo("admin@mail.com");
        assertThat(guardado.getValue().getPasswordHash()).isEqualTo("hash");
        assertThat(guardado.getValue().getRol()).isEqualTo(Rol.ADMIN);
    }

    @Test
    void siYaExisteNoHasheaNiGuarda() {
        when(usuarioRepository.existsByEmail("admin@mail.com")).thenReturn(true);

        boolean creado = servicio.crearSiNoExiste("ADMIN@mail.com", "Admin1234");

        assertThat(creado).isFalse();
        verify(passwordEncoder, never()).encode(anyString());
        verify(usuarioRepository, never()).saveAndFlush(any());
        verify(usuarioRepository, never()).save(any());
    }

    @Test
    void siOtraInstanciaLoCreoAlMismoTiempoSeTrataComoExistente() {
        DataIntegrityViolationException duplicado = new DataIntegrityViolationException("duplicado",
                new ConstraintViolationException("duplicate key", new SQLException("23505"), "uk_usuario_email"));
        when(usuarioRepository.existsByEmail("admin@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("Admin1234")).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(duplicado);

        boolean creado = servicio.crearSiNoExiste("admin@mail.com", "Admin1234");

        assertThat(creado).isFalse();
    }

    @Test
    void otraViolacionDeIntegridadNoSeConfundeConElAdminExistente() {
        DataIntegrityViolationException otra = new DataIntegrityViolationException("rol inválido",
                new ConstraintViolationException("check", new SQLException("23514"), "ck_usuario_rol"));
        when(usuarioRepository.existsByEmail("admin@mail.com")).thenReturn(false);
        when(passwordEncoder.encode("Admin1234")).thenReturn("hash");
        when(usuarioRepository.saveAndFlush(any(Usuario.class))).thenThrow(otra);

        assertThatThrownBy(() -> servicio.crearSiNoExiste("admin@mail.com", "Admin1234")).isSameAs(otra);
    }
}
