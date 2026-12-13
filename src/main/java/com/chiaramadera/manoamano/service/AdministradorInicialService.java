package com.chiaramadera.manoamano.service;

import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Alta del administrador inicial (S5, D05). */
@Service
public class AdministradorInicialService {

    static final String NOMBRE = "Administrador";

    private final UsuarioRepository usuarioRepository;

    private final PasswordEncoder passwordEncoder;

    public AdministradorInicialService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /**
     * Crea el usuario ADMIN si no existe ninguno con ese email; si existe, no lo modifica.
     *
     * <p>No abre una transacción propia: el INSERT corre en la transacción de {@code saveAndFlush}, y
     * si otra instancia creó el mismo email al mismo tiempo, la violación de {@code uk_usuario_email}
     * se atrapa fuera de ella. Dentro de una transacción externa la dejaría marcada para rollback y el
     * commit fallaría aunque se atrape la excepción.
     *
     * @return {@code true} si lo creó, {@code false} si ya existía
     */
    public boolean crearSiNoExiste(String email, String password) {
        String normalizado = Usuario.normalizarEmail(email);
        if (usuarioRepository.existsByEmail(normalizado)) {
            return false;
        }
        Usuario admin = new Usuario(NOMBRE, normalizado, passwordEncoder.encode(password), Rol.ADMIN);
        try {
            usuarioRepository.saveAndFlush(admin);
            return true;
        } catch (DataIntegrityViolationException ex) {
            // Otra instancia lo creó entre la verificación y el INSERT
            if (Restricciones.viola(ex, Restricciones.UK_USUARIO_EMAIL)) {
                return false;
            }
            throw ex;
        }
    }
}
