package com.chiaramadera.manoamano.exception;

import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ControllerDePrueba())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
    }

    @Test
    void datosInvalidosDevuelve400ConElCampoQueFalla() throws Exception {
        mockMvc.perform(post("/prueba")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value(containsString("nombre")))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.path").value("/prueba"));
    }

    @Test
    void jsonMalformadoDevuelve400() throws Exception {
        mockMvc.perform(post("/prueba")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{no es json"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.status").value(400))
                .andExpect(jsonPath("$.error").value("SOLICITUD_INVALIDA"))
                .andExpect(jsonPath("$.path").value("/prueba"));
    }

    @Test
    void metodoNoPermitidoDevuelve405() throws Exception {
        mockMvc.perform(get("/prueba"))
                .andExpect(status().isMethodNotAllowed())
                .andExpect(jsonPath("$.status").value(405))
                .andExpect(jsonPath("$.error").value("METODO_NO_PERMITIDO"));
    }

    @Test
    void accesoDenegadoDevuelve403() throws Exception {
        mockMvc.perform(get("/prueba/prohibido"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.status").value(403))
                .andExpect(jsonPath("$.error").value("ACCESO_DENEGADO"));
    }

    @Test
    void errorInesperadoDevuelve500SinExponerElDetalle() throws Exception {
        mockMvc.perform(get("/prueba/falla"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.status").value(500))
                .andExpect(jsonPath("$.error").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.mensaje").value(not(containsString("detalle secreto"))))
                .andExpect(jsonPath("$.path").value("/prueba/falla"));
    }

    record PedidoDePrueba(@NotBlank String nombre) {
    }

    @RestController
    static class ControllerDePrueba {

        @PostMapping("/prueba")
        String crear(@Valid @RequestBody PedidoDePrueba pedido) {
            return pedido.nombre();
        }

        @GetMapping("/prueba/prohibido")
        String prohibido() {
            throw new AccessDeniedException("sin permiso");
        }

        @GetMapping("/prueba/falla")
        String falla() {
            throw new IllegalStateException("detalle secreto");
        }
    }
}
