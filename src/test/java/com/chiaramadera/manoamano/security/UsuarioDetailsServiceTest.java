package com.chiaramadera.manoamano.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.when;

import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

@ExtendWith(MockitoExtension.class)
class UsuarioDetailsServiceTest {

    @Mock
    private UsuarioRepository usuarioRepository;

    @Test
    void cargaElUsuarioPorEmailNormalizadoConSuHashYRol() {
        when(usuarioRepository.findByEmail("ana@mail.com"))
                .thenReturn(Optional.of(new Usuario("Ana", "ana@mail.com", "hash", Rol.ADMIN)));

        UserDetails usuario = new UsuarioDetailsService(usuarioRepository).loadUserByUsername(" Ana@Mail.com ");

        assertThat(usuario.getUsername()).isEqualTo("ana@mail.com");
        assertThat(usuario.getPassword()).isEqualTo("hash");
        assertThat(usuario.getAuthorities()).extracting(GrantedAuthority::getAuthority).containsExactly("ROLE_ADMIN");
    }

    @Test
    void unEmailInexistenteLanzaUsernameNotFound() {
        when(usuarioRepository.findByEmail("beto@mail.com")).thenReturn(Optional.empty());

        assertThatThrownBy(() -> new UsuarioDetailsService(usuarioRepository).loadUserByUsername("beto@mail.com"))
                .isInstanceOf(UsernameNotFoundException.class);
    }
}
