package com.chiaramadera.manoamano.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Regla de contraseñas "8+ con letra y número" (S1), la única definición que comparten el registro y
 * el administrador inicial (S5).
 *
 * <ul>
 *   <li>obligatoria ("es obligatoria");</li>
 *   <li>entre {@value #MINIMO_CARACTERES} y {@value #MAXIMO_CARACTERES} caracteres contados en code
 *       points, así un emoji cuenta como un carácter y no como dos unidades UTF-16 (R3-001);</li>
 *   <li>al menos una letra y al menos un número;</li>
 *   <li>como máximo {@value #MAXIMO_BYTES} bytes en UTF-8, el límite de BCrypt.</li>
 * </ul>
 *
 * Cada regla incumplida se informa por separado. Ningún mensaje incluye el valor validado.
 *
 * <p>El validador propio de la anotación, {@link LongitudEnCodePointsValidator}, solo controla el largo
 * en code points: {@link #message()} se usa únicamente para esa regla, y las restricciones compuestas
 * ({@code @NotBlank}, {@code @Pattern}, {@link MaximoBytes}) conservan sus propios mensajes.
 */
@NotBlank(message = "es obligatoria")
@Pattern(regexp = "(?=.*\\p{L})(?=.*\\d).*", flags = Pattern.Flag.DOTALL,
        message = "debe tener al menos una letra y un número")
@MaximoBytes(PasswordSegura.MAXIMO_BYTES)
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = LongitudEnCodePointsValidator.class)
public @interface PasswordSegura {

    int MINIMO_CARACTERES = 8;

    int MAXIMO_CARACTERES = 72;

    /** BCrypt solo usa los primeros 72 bytes de la contraseña. */
    int MAXIMO_BYTES = 72;

    /** Mensaje de la regla de largo en code points; las restricciones compuestas tienen el suyo. */
    String message() default "debe tener entre " + MINIMO_CARACTERES + " y " + MAXIMO_CARACTERES + " caracteres";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
