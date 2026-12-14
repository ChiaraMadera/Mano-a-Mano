package com.chiaramadera.manoamano.repository;

import com.chiaramadera.manoamano.model.Usuario;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface UsuarioRepository extends JpaRepository<Usuario, Long> {

    /** Espera el email ya normalizado (ver {@link Usuario#normalizarEmail(String)}). */
    boolean existsByEmail(String email);

    /** Espera el email ya normalizado (ver {@link Usuario#normalizarEmail(String)}). */
    Optional<Usuario> findByEmail(String email);
}
