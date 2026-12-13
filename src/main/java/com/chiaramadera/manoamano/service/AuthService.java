package com.chiaramadera.manoamano.service;

import com.chiaramadera.manoamano.dto.RegistroRequest;
import com.chiaramadera.manoamano.dto.UsuarioResponse;
import com.chiaramadera.manoamano.exception.ErrorNegocio;
import com.chiaramadera.manoamano.exception.NegocioException;
import com.chiaramadera.manoamano.mapper.UsuarioMapper;
import com.chiaramadera.manoamano.model.Rol;
import com.chiaramadera.manoamano.model.Usuario;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import org.hibernate.exception.ConstraintViolationException;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    /** Constraint UNIQUE de V1 sobre {@code usuario.email}. */
    private static final String RESTRICCION_EMAIL_UNICO = "uk_usuario_email";

    private final UsuarioRepository usuarioRepository;

    private final PasswordEncoder passwordEncoder;

    private final UsuarioMapper usuarioMapper;

    public AuthService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            UsuarioMapper usuarioMapper) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.usuarioMapper = usuarioMapper;
    }

    /**
     * Registra un usuario con rol USER y la contraseña hasheada con BCrypt.
     *
     * @throws NegocioException {@link ErrorNegocio#EMAIL_DUPLICADO} si el email ya está registrado
     */
    @Transactional
    public UsuarioResponse registrar(RegistroRequest pedido) {
        String email = Usuario.normalizarEmail(pedido.email());
        if (usuarioRepository.existsByEmail(email)) {
            throw new NegocioException(ErrorNegocio.EMAIL_DUPLICADO);
        }
        Usuario usuario = new Usuario(pedido.nombre(), email, passwordEncoder.encode(pedido.password()), Rol.USER);
        try {
            // flush para que la constraint salte acá y no al commit
            return usuarioMapper.aRespuesta(usuarioRepository.saveAndFlush(usuario));
        } catch (DataIntegrityViolationException ex) {
            // Otro pedido registró el mismo email entre la verificación y el INSERT
            if (violaRestriccion(ex, RESTRICCION_EMAIL_UNICO)) {
                throw new NegocioException(ErrorNegocio.EMAIL_DUPLICADO, ex);
            }
            throw ex;
        }
    }

    private static boolean violaRestriccion(Throwable ex, String restriccion) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof ConstraintViolationException violacion
                    && restriccion.equalsIgnoreCase(violacion.getConstraintName())) {
                return true;
            }
            if (causa.getCause() == causa) {
                return false;
            }
        }
        return false;
    }
}
