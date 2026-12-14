package com.chiaramadera.manoamano.validation;

import jakarta.validation.Constraint;
import jakarta.validation.Payload;
import java.lang.annotation.ElementType;
import java.lang.annotation.Retention;
import java.lang.annotation.RetentionPolicy;
import java.lang.annotation.Target;

/**
 * Limita el largo en bytes UTF-8 de un texto. BCrypt solo admite 72 bytes, y una contraseña de
 * 72 caracteres o menos con letras acentuadas puede superarlos. {@code null} se considera válido.
 */
@Target({ElementType.FIELD, ElementType.PARAMETER, ElementType.RECORD_COMPONENT, ElementType.ANNOTATION_TYPE})
@Retention(RetentionPolicy.RUNTIME)
@Constraint(validatedBy = MaximoBytesValidator.class)
public @interface MaximoBytes {

    int value();

    String message() default "no puede superar los {value} bytes";

    Class<?>[] groups() default {};

    Class<? extends Payload>[] payload() default {};
}
