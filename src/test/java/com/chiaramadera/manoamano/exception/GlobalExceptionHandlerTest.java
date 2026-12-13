package com.chiaramadera.manoamano.exception;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.hamcrest.Matchers.notNullValue;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import ch.qos.logback.classic.Level;
import ch.qos.logback.classic.Logger;
import ch.qos.logback.classic.spi.ILoggingEvent;
import ch.qos.logback.core.read.ListAppender;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Constraint;
import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import jakarta.validation.Payload;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;
import java.nio.charset.StandardCharsets;
import java.util.List;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.slf4j.LoggerFactory;
import org.springframework.core.MethodParameter;
import org.springframework.http.MediaType;
import org.springframework.http.converter.HttpMessageNotWritableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.validation.BeanPropertyBindingResult;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.context.request.async.AsyncRequestTimeoutException;
import org.springframework.web.util.WebUtils;

class GlobalExceptionHandlerTest {

    private MockMvc mockMvc;

    private Logger logger;

    private ListAppender<ILoggingEvent> eventos;

    @BeforeEach
    void setUp() {
        mockMvc = MockMvcBuilders.standaloneSetup(new ControllerDePrueba())
                .setControllerAdvice(new GlobalExceptionHandler())
                .build();
        logger = (Logger) LoggerFactory.getLogger(GlobalExceptionHandler.class);
        eventos = new ListAppender<>();
        eventos.start();
        logger.addAppender(eventos);
    }

    @AfterEach
    void tearDown() {
        logger.detachAppender(eventos);
        eventos.stop();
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
    void elMensajeDeDatosInvalidosOrdenaPorCampoYDespuesPorMensaje() throws Exception {
        // "alias" falla dos veces y va antes que "nombre" aunque esté declarado después
        mockMvc.perform(post("/prueba/varios")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"nombre\": \"\", \"alias\": \"A\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value(
                        "alias: debe tener al menos 3 letras; alias: solo admite minúsculas; nombre: es obligatorio"));
    }

    @Test
    void elMensajeDeDatosInvalidosIncluyeLosErroresGlobales() throws Exception {
        mockMvc.perform(post("/prueba/rango")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"minimo\": 5, \"maximo\": 1}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value(
                        "pedidoConRango: el mínimo no puede superar al máximo"));
    }

    @Test
    void sinErroresDetalladosElMensajeDeDatosInvalidosEsGenerico() throws Exception {
        mockMvc.perform(get("/prueba/sin-errores"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("DATOS_INVALIDOS"))
                .andExpect(jsonPath("$.mensaje").value("Los datos enviados no son válidos"));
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
                .andExpect(jsonPath("$.error").value("ACCESO_DENEGADO"))
                .andExpect(jsonPath("$.mensaje").value("No tenés permiso para realizar esta acción"))
                .andExpect(jsonPath("$.path").value("/prueba/prohibido"));
    }

    @Test
    void unErrorDeNegocioDevuelveSuStatusCodigoYMensajeDelCatalogo() throws Exception {
        mockMvc.perform(get("/prueba/negocio"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.status").value(409))
                .andExpect(jsonPath("$.error").value("EMAIL_DUPLICADO"))
                .andExpect(jsonPath("$.mensaje").value("El email ya está registrado"))
                .andExpect(jsonPath("$.timestamp").value(notNullValue()))
                .andExpect(jsonPath("$.path").value("/prueba/negocio"));

        assertThat(eventos.list).noneMatch(evento -> evento.getLevel() == Level.ERROR);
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

    @Test
    void errorInesperadoMarcaLaExcepcionEnLaRequest() throws Exception {
        MvcResult resultado = mockMvc.perform(get("/prueba/falla")).andReturn();

        assertThat(resultado.getRequest().getAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE))
                .isInstanceOf(IllegalStateException.class);
    }

    @Test
    void unErrorDelServidorDeSpringDevuelveApiErrorYSeRegistraEnElLog() throws Exception {
        mockMvc.perform(get("/prueba/timeout"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.status").value(503))
                .andExpect(jsonPath("$.error").value("ERROR_INTERNO"))
                .andExpect(jsonPath("$.path").value("/prueba/timeout"));

        List<ILoggingEvent> errores = eventos.list.stream()
                .filter(evento -> evento.getLevel() == Level.ERROR)
                .toList();
        assertThat(errores).hasSize(1);
        assertThat(errores.getFirst().getThrowableProxy()).isNotNull();
        assertThat(errores.getFirst().getThrowableProxy().getClassName())
                .isEqualTo(AsyncRequestTimeoutException.class.getName());
    }

    @Test
    void un500DeSpringDevuelveApiErrorYMarcaLaExcepcionEnLaRequest() throws Exception {
        MvcResult resultado = mockMvc.perform(get("/prueba/no-escribible"))
                .andExpect(status().isInternalServerError())
                .andExpect(jsonPath("$.error").value("ERROR_INTERNO"))
                .andReturn();

        assertThat(resultado.getRequest().getAttribute(WebUtils.ERROR_EXCEPTION_ATTRIBUTE))
                .isInstanceOf(HttpMessageNotWritableException.class);
    }

    @Test
    void siLaRespuestaYaSeEnvioNoSeAgregaElApiError() throws Exception {
        mockMvc.perform(get("/prueba/enviada"))
                .andExpect(content().string("parcial"));
    }

    record PedidoDePrueba(@NotBlank String nombre) {
    }

    record PedidoConVariosCampos(
            @NotBlank(message = "es obligatorio") String nombre,
            @Size(min = 3, message = "debe tener al menos 3 letras")
            @Pattern(regexp = "[a-z]+", message = "solo admite minúsculas") String alias) {
    }

    @RangoValido
    record PedidoConRango(int minimo, int maximo) {
    }

    /** Restricción de clase: genera un error global, no un error de campo. */
    @Target(ElementType.TYPE)
    @Retention(RetentionPolicy.RUNTIME)
    @Constraint(validatedBy = ValidadorDeRango.class)
    @interface RangoValido {

        String message() default "el mínimo no puede superar al máximo";

        Class<?>[] groups() default {};

        Class<? extends Payload>[] payload() default {};
    }

    // Público para que Hibernate Validator pueda instanciarlo por reflexión
    public static class ValidadorDeRango implements ConstraintValidator<RangoValido, PedidoConRango> {

        public ValidadorDeRango() {
        }

        @Override
        public boolean isValid(PedidoConRango pedido, ConstraintValidatorContext contexto) {
            return pedido == null || pedido.minimo() <= pedido.maximo();
        }
    }

    @RestController
    static class ControllerDePrueba {

        @PostMapping("/prueba")
        String crear(@Valid @RequestBody PedidoDePrueba pedido) {
            return pedido.nombre();
        }

        @PostMapping("/prueba/varios")
        String crearVarios(@Valid @RequestBody PedidoConVariosCampos pedido) {
            return pedido.nombre();
        }

        @PostMapping("/prueba/rango")
        String crearRango(@Valid @RequestBody PedidoConRango pedido) {
            return "ok";
        }

        @GetMapping("/prueba/sin-errores")
        String sinErrores() throws Exception {
            // Una validación rechazada sin errores de campo ni globales
            MethodParameter parametro = new MethodParameter(
                    ControllerDePrueba.class.getDeclaredMethod("crear", PedidoDePrueba.class), 0);
            throw new MethodArgumentNotValidException(parametro,
                    new BeanPropertyBindingResult(new PedidoDePrueba("x"), "pedidoDePrueba"));
        }

        @GetMapping("/prueba/prohibido")
        String prohibido() {
            throw new AccessDeniedException("sin permiso");
        }

        @GetMapping("/prueba/negocio")
        String negocio() {
            throw new NegocioException(ErrorNegocio.EMAIL_DUPLICADO);
        }

        @GetMapping("/prueba/falla")
        String falla() {
            throw new IllegalStateException("detalle secreto");
        }

        @GetMapping("/prueba/timeout")
        String timeout() {
            throw new AsyncRequestTimeoutException();
        }

        @GetMapping("/prueba/no-escribible")
        String noEscribible() {
            throw new HttpMessageNotWritableException("no se pudo escribir");
        }

        @GetMapping("/prueba/enviada")
        void enviada(HttpServletResponse response) throws IOException {
            // Por el mismo stream que usan los conversores, para que un ApiError se sumaría al final
            response.getOutputStream().write("parcial".getBytes(StandardCharsets.UTF_8));
            response.flushBuffer();
            throw new AsyncRequestTimeoutException();
        }
    }
}
