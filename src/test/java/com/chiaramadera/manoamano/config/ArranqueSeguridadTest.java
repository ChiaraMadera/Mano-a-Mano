package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;

import com.chiaramadera.manoamano.TestcontainersConfiguration;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.system.CapturedOutput;
import org.springframework.boot.test.system.OutputCaptureExtension;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.TestPropertySource;

/**
 * S4: el arranque no genera el usuario en memoria de Spring Boot. La propiedad propia fuerza
 * un contexto nuevo, así el arranque ocurre mientras se captura la salida.
 */
@ExtendWith(OutputCaptureExtension.class)
@Import(TestcontainersConfiguration.class)
@SpringBootTest
@TestPropertySource(properties = "prueba.contexto=arranque-seguridad")
class ArranqueSeguridadTest {

    @Test
    void elLogDeArranqueNoMuestraUnaPasswordGenerada(CapturedOutput salida) {
        // Control: la captura incluye el arranque del contexto
        assertThat(salida.getOut()).contains("Started ArranqueSeguridadTest");
        assertThat(salida.getAll()).doesNotContain("Using generated security password");
    }
}
