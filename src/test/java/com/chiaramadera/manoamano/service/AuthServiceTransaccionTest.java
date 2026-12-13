package com.chiaramadera.manoamano.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doAnswer;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import com.chiaramadera.manoamano.dto.LoginRequest;
import com.chiaramadera.manoamano.dto.RegistroRequest;
import com.chiaramadera.manoamano.exception.NegocioException;
import com.chiaramadera.manoamano.repository.UsuarioRepository;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Import;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoSpyBean;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * S7 (c): la comparación BCrypt del login corre fuera de toda transacción, con la búsqueda del
 * usuario ya terminada y sin recursos (conexión, EntityManager) ligados al hilo.
 */
@Import(TestcontainersConfiguration.class)
@SpringBootTest
class AuthServiceTransaccionTest {

    private static final String PASSWORD = "secreta123";

    @Autowired
    private AuthService authService;

    @Autowired
    private UsuarioRepository usuarioRepository;

    @MockitoSpyBean
    private PasswordEncoder passwordEncoder;

    /** Estado observado dentro de cada llamada a matches. */
    private final List<String> observado = new ArrayList<>();

    @BeforeEach
    void preparar() {
        usuarioRepository.findByEmail("ana@mail.com").ifPresent(usuarioRepository::delete);
        authService.registrar(new RegistroRequest("Ana", "ana@mail.com", PASSWORD));
        doAnswer(invocacion -> {
            observado.add("transaccion=" + TransactionSynchronizationManager.isActualTransactionActive()
                    + ", recursos=" + TransactionSynchronizationManager.getResourceMap().size());
            return invocacion.callRealMethod();
        }).when(passwordEncoder).matches(anyString(), anyString());
    }

    @AfterEach
    void limpiar() {
        usuarioRepository.findByEmail("ana@mail.com").ifPresent(usuarioRepository::delete);
    }

    @Test
    void elLoginExitosoComparaFueraDeLaTransaccion() {
        authService.login(new LoginRequest("ana@mail.com", PASSWORD));

        assertThat(observado).containsExactly("transaccion=false, recursos=0");
    }

    @Test
    void laPasswordIncorrectaSeComparaFueraDeLaTransaccion() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("ana@mail.com", "otraClave456")))
                .isInstanceOf(NegocioException.class);

        assertThat(observado).containsExactly("transaccion=false, recursos=0");
    }

    @Test
    void elEmailInexistenteSeComparaFueraDeLaTransaccion() {
        assertThatThrownBy(() -> authService.login(new LoginRequest("beto@mail.com", PASSWORD)))
                .isInstanceOf(NegocioException.class);

        assertThat(observado).containsExactly("transaccion=false, recursos=0");
    }
}
