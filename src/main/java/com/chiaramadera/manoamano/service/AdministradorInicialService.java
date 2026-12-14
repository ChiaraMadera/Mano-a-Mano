package com.chiaramadera.manoamano.service;

import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

/** Alta del administrador inicial (S5, S8, D05, D12). */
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
     * Crea el usuario ADMIN si no existe ninguno con ese email. Si existe como ADMIN, no lo modifica; si
     * existe con otro rol, falla, porque la aplicación quedaría sin administrador.
     *
     * <p>No abre una transacción propia: el INSERT corre en la transacción de {@code saveAndFlush}, y
     * si otra instancia (o un registro) creó el mismo email al mismo tiempo, la violación de
     * {@code uk_usuario_email} se atrapa fuera de ella; entonces se vuelve a leer la cuenta y se aplica la
     * misma regla. Dentro de una transacción externa la violación la dejaría marcada para rollback.
     *
     * @return {@code true} si lo creó, {@code false} si ya existía como ADMIN
     * @throws IllegalStateException si existe una cuenta con ese email y no es ADMIN; el mensaje nunca
     *                               incluye la contraseña
     */
    public boolean crearSiNoExiste(String email, String password) {
        String normalizado = Usuario.normalizarEmail(email);
        var existente = usuarioRepository.findByEmail(normalizado);
        if (existente.isPresent()) {
            exigirAdmin(existente.get());
            return false;
        }
        Usuario admin = new Usuario(NOMBRE, normalizado, passwordEncoder.encode(password), Rol.ADMIN);
        try {
            usuarioRepository.saveAndFlush(admin);
            return true;
        } catch (DataIntegrityViolationException ex) {
            if (!Restricciones.viola(ex, Restricciones.UK_USUARIO_EMAIL)) {
                throw ex;
            }
            // Otra instancia o un registro lo creó entre la lectura y el INSERT
            Usuario creadoEnParalelo = usuarioRepository.findByEmail(normalizado).orElseThrow(() -> ex);
            exigirAdmin(creadoEnParalelo);
            return false;
        }
    }

    private static void exigirAdmin(Usuario usuario) {
        if (usuario.getRol() != Rol.ADMIN) {
            throw new IllegalStateException("No se puede crear el administrador inicial: ya existe una cuenta con "
                    + "ADMIN_EMAIL (app.admin.email) " + usuario.getEmail() + " y rol " + usuario.getRol()
                    + ". Usá otro ADMIN_EMAIL o corregí esa cuenta.");
        }
    }
}
