package com.chiaramadera.manoamano.validation;

import jakarta.validation.ConstraintValidator;
import jakarta.validation.ConstraintValidatorContext;
import java.nio.charset.StandardCharsets;

public class MaximoBytesValidator implements ConstraintValidator<MaximoBytes, String> {

    private int maximo;

    @Override
    public void initialize(MaximoBytes anotacion) {
        maximo = anotacion.value();
    }

    @Override
    public boolean isValid(String valor, ConstraintValidatorContext contexto) {
        return valor == null || !superaBytes(valor, maximo);
    }

    /**
     * Indica si el texto ocupa más de {@code maximo} bytes en UTF-8. Con un texto enorme corta enseguida:
     * cada unidad UTF-16 ocupa al menos un byte, así que si hay más unidades que bytes permitidos ya se
     * pasó, sin convertir el texto completo.
     */
    public static boolean superaBytes(String valor, int maximo) {
        return valor.length() > maximo || valor.getBytes(StandardCharsets.UTF_8).length > maximo;
    }
}
