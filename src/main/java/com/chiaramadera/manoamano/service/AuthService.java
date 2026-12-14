package com.chiaramadera.manoamano.service;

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
import com.chiaramadera.manoamano.validation.MaximoBytesValidator;
import com.chiaramadera.manoamano.validation.PasswordSegura;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AuthService {

    private final UsuarioRepository usuarioRepository;

    private final PasswordEncoder passwordEncoder;

    /** Contraseña para el hash ficticio; no corresponde a ningún usuario. */
    private static final String PASSWORD_FICTICIA = "contraseña-ficticia-para-igualar-tiempos-1";

    private final UsuarioMapper usuarioMapper;

    private final JwtService jwtService;

    /** Se calcula una sola vez al construir el servicio, no en el primer pedido. */
    private final String hashFicticio;

    public AuthService(UsuarioRepository usuarioRepository, PasswordEncoder passwordEncoder,
            UsuarioMapper usuarioMapper, JwtService jwtService) {
        this.usuarioRepository = usuarioRepository;
        this.passwordEncoder = passwordEncoder;
        this.usuarioMapper = usuarioMapper;
        this.jwtService = jwtService;
        this.hashFicticio = passwordEncoder.encode(PASSWORD_FICTICIA);
    }

    /**
     * Verifica las credenciales y emite un token.
     *
     * @throws NegocioException {@link ErrorNegocio#CREDENCIALES_INVALIDAS} si el email no existe o la
     *                          contraseña no coincide, con el mismo mensaje en los dos casos
     */
    // Sin @Transactional: la búsqueda termina y libera la conexión antes de la comparación BCrypt,
    // que es lenta a propósito y no debe retener una conexión del pool.
    public LoginResponse login(LoginRequest pedido) {
        // BCrypt solo compara los primeros 72 bytes: una contraseña más larga podría entrar con el prefijo
        // de la real, y una enorme gasta CPU y memoria. Ninguna registrada supera el límite, así que se
        // rechaza sin llegar a BCrypt, con una comparación ficticia para no cambiar el tiempo de respuesta.
        if (MaximoBytesValidator.superaBytes(pedido.password(), PasswordSegura.MAXIMO_BYTES)) {
            passwordEncoder.matches(PASSWORD_FICTICIA, hashFicticio);
            throw new NegocioException(ErrorNegocio.CREDENCIALES_INVALIDAS);
        }
        Usuario usuario = usuarioRepository.findByEmail(Usuario.normalizarEmail(pedido.email())).orElse(null);
        if (usuario == null) {
            // Compara igual contra un hash BCrypt para que el tiempo de respuesta no revele si el email existe
            passwordEncoder.matches(pedido.password(), hashFicticio);
            throw new NegocioException(ErrorNegocio.CREDENCIALES_INVALIDAS);
        }
        if (!passwordEncoder.matches(pedido.password(), usuario.getPasswordHash())) {
            throw new NegocioException(ErrorNegocio.CREDENCIALES_INVALIDAS);
        }
        TokenEmitido emitido = jwtService.emitir(usuario.getId(), usuario.getRol());
        return LoginResponse.bearer(emitido.token(), emitido.expiraEn(), usuarioMapper.aRespuesta(usuario));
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
            if (Restricciones.viola(ex, Restricciones.UK_USUARIO_EMAIL)) {
                throw new NegocioException(ErrorNegocio.EMAIL_DUPLICADO, ex);
            }
            throw ex;
        }
    }
}
