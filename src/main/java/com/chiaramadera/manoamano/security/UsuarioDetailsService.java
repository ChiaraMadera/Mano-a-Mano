package com.chiaramadera.manoamano.security;

import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import org.springframework.security.core.userdetails.User;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Usuarios de Spring Security leídos de la tabla {@code usuario}, con la autoridad {@code ROLE_<rol>}.
 *
 * <p>Con este bean Spring Boot ya no crea su usuario en memoria (ni loguea
 * "Using generated security password"). Las requests se autentican con JWT en
 * {@link JwtAuthenticationFilter} y el login lo resuelve {@code AuthService}.
 */
@Service
public class UsuarioDetailsService implements UserDetailsService {

    private final UsuarioRepository usuarioRepository;

    public UsuarioDetailsService(UsuarioRepository usuarioRepository) {
        this.usuarioRepository = usuarioRepository;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        Usuario usuario = usuarioRepository.findByEmail(Usuario.normalizarEmail(email))
                .orElseThrow(() -> new UsernameNotFoundException("Usuario inexistente"));
        return User.withUsername(usuario.getEmail())
                .password(usuario.getPasswordHash())
                .roles(usuario.getRol().name())
                .build();
    }
}
