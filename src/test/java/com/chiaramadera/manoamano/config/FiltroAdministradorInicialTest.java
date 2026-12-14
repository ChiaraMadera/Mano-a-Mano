package com.chiaramadera.manoamano.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.util.concurrent.atomic.AtomicBoolean;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

@ExtendWith(MockitoExtension.class)
class FiltroAdministradorInicialTest {

    @Mock
    private AdministradorInicial administradorInicial;

    @Test
    void respondeNoDisponibleYNoContinuaMientrasElAdministradorNoEstaInicializado() throws Exception {
        when(administradorInicial.estaInicializado()).thenReturn(false);
        FiltroAdministradorInicial filtro = new FiltroAdministradorInicial(administradorInicial);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        AtomicBoolean continuo = new AtomicBoolean();

        filtro.doFilter(new MockHttpServletRequest(), respuesta,
                (solicitud, respuestaFiltrada) -> continuo.set(true));

        assertThat(respuesta.getStatus()).isEqualTo(503);
        assertThat(continuo).isFalse();
    }

    @Test
    void continuaCuandoElAdministradorEstaInicializado() throws Exception {
        when(administradorInicial.estaInicializado()).thenReturn(true);
        FiltroAdministradorInicial filtro = new FiltroAdministradorInicial(administradorInicial);
        MockHttpServletResponse respuesta = new MockHttpServletResponse();
        AtomicBoolean continuo = new AtomicBoolean();

        filtro.doFilter(new MockHttpServletRequest(), respuesta,
                (solicitud, respuestaFiltrada) -> continuo.set(true));

        assertThat(respuesta.getStatus()).isEqualTo(200);
        assertThat(continuo).isTrue();
    }
}
