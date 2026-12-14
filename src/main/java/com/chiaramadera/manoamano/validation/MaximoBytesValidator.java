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
        return valor == null || valor.getBytes(StandardCharsets.UTF_8).length <= maximo;
    }
}
