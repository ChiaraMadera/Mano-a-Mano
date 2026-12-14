package com.chiaramadera.manoamano.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;

/**
 * Regla de largo de {@link PasswordSegura}: cuenta code points, no unidades UTF-16 como {@code @Size}.
 * {@code null} se considera válido; lo rechaza {@code @NotBlank}.
 */
public class LongitudEnCodePointsValidator implements ConstraintValidator<PasswordSegura, String> {

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext contexto) {
        if (valor == null) {
            return true;
        }
        int caracteres = valor.codePointCount(0, valor.length());
        return caracteres >= PasswordSegura.MINIMO_CARACTERES && caracteres <= PasswordSegura.MAXIMO_CARACTERES;
    }
}
