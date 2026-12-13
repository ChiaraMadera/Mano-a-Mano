package com.chiaramadera.manoamano.config;

import com.chiaramadera.manoamano.service.AdministradorInicialService;
import com.chiaramadera.manoamano.validation.PasswordSegura;
import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validator;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * Crea el administrador inicial al arrancar (S5, D05).
 *
 * <p>Las variables se validan al crear el bean, así la aplicación no arranca si faltan o son
 * inválidas; el mensaje nombra la variable a corregir y nunca incluye la contraseña. El alta ocurre
 * cuando el contexto ya está listo: si el email ya existe, el usuario no se toca.
 */
@Component
@EnableConfigurationProperties(AdminProperties.class)
public class AdministradorInicial implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdministradorInicial.class);

    /** Propiedad de {@link AdminProperties} → variable de entorno y propiedad que la configura. */
    private static final Map<String, String> VARIABLES = Map.of(
            "email", "ADMIN_EMAIL (app.admin.email)",
            "password", "ADMIN_PASSWORD (app.admin.password)");

    private static final String REGLA_PASSWORD = "entre " + PasswordSegura.MINIMO_CARACTERES + " y "
            + PasswordSegura.MAXIMO_CARACTERES + " caracteres, al menos una letra y un número, y como máximo "
            + PasswordSegura.MAXIMO_BYTES + " bytes";

    private final AdminProperties propiedades;

    private final AdministradorInicialService servicio;

    public AdministradorInicial(AdminProperties propiedades, Validator validator,
            AdministradorInicialService servicio) {
        validar(propiedades, validator);
        this.propiedades = propiedades;
        this.servicio = servicio;
    }

    @Override
    public void run(ApplicationArguments argumentos) {
        if (servicio.crearSiNoExiste(propiedades.email(), propiedades.password())) {
            log.info("Administrador inicial creado");
        } else {
            log.info("El administrador inicial ya existe; no se modifica");
        }
    }

    private static void validar(AdminProperties propiedades, Validator validator) {
        Set<ConstraintViolation<AdminProperties>> violaciones = validator.validate(propiedades);
        if (violaciones.isEmpty()) {
            return;
        }
        // Solo los mensajes de las restricciones, ordenados: nunca el valor rechazado
        Map<String, String> porCampo = violaciones.stream().collect(Collectors.groupingBy(
                violacion -> violacion.getPropertyPath().toString(), TreeMap::new,
                Collectors.mapping(ConstraintViolation::getMessage,
                        Collectors.collectingAndThen(Collectors.toCollection(TreeSet::new),
                                mensajes -> String.join(", ", mensajes)))));
        StringBuilder mensaje = new StringBuilder("No se puede crear el administrador inicial.");
        porCampo.forEach((campo, errores) -> {
            mensaje.append(" Corregí ").append(VARIABLES.getOrDefault(campo, campo)).append(": ").append(errores)
                    .append('.');
            if ("password".equals(campo)) {
                mensaje.append(" La contraseña necesita ").append(REGLA_PASSWORD).append('.');
            }
        });
        throw new IllegalStateException(mensaje.toString());
    }
}
