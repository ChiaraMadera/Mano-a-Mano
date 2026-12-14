package com.chiaramadera.manoamano.validation;

import static org.assertj.core.api.Assertions.assertThat;

import jakarta.validation.ConstraintViolation;
import jakarta.validation.Validation;
import jakarta.validation.Validator;
import jakarta.validation.ValidatorFactory;
import java.util.List;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullAndEmptySource;
import org.junit.jupiter.params.provider.ValueSource;

/** Regla "8+ con letra y número" (S1, R3-001): el largo se cuenta en code points, con tope de 72 bytes. */
class PasswordSeguraTest {

    /** U+1F600, fuera del plano básico: 1 code point, 2 unidades UTF-16 y 4 bytes UTF-8. */
    private static final String EMOJI = "\uD83D\uDE00";

    private static ValidatorFactory fabrica;

    private static Validator validator;

    record Pedido(@PasswordSegura String password) {
    }

    @BeforeAll
    static void crearValidator() {
        fabrica = Validation.buildDefaultValidatorFactory();
        validator = fabrica.getValidator();
    }

    @AfterAll
    static void cerrar() {
        fabrica.close();
    }

    @ParameterizedTest
    @ValueSource(strings = {"abcdefg1", "1234567a", "secreta123", "abc123" + EMOJI + EMOJI})
    void unaPasswordQueCumpleLaReglaEsValida(String password) {
        assertThat(errores(password)).isEmpty();
    }

    @Test
    void cincoCaracteresVisiblesConTresEmojiNoLleganAlMinimo() {
        String password = "a1" + EMOJI + EMOJI + EMOJI;
        // Control: con @Size (unidades UTF-16) contaba 8
        assertThat(password).hasSize(8);

        assertThat(errores(password)).containsExactly("debe tener entre 8 y 72 caracteres");
    }

    @Test
    void ochoCodePointsConEmojiLleganAlMinimo() {
        String password = "abc123" + EMOJI + EMOJI;
        assertThat(password.codePointCount(0, password.length())).isEqualTo(8);

        assertThat(errores(password)).isEmpty();
    }

    @Test
    void sieteCaracteresConLetraYNumeroNoLleganAlMinimo() {
        assertThat(errores("abcdef1")).containsExactly("debe tener entre 8 y 72 caracteres");
    }

    @Test
    void setentaYTresCaracteresSuperanElMaximo() {
        assertThat(errores("a".repeat(72) + "1"))
                .containsExactly("debe tener entre 8 y 72 caracteres", "no puede superar los 72 bytes");
    }

    @Test
    void masDe72BytesSeRechazaAunqueTengaMenosDe72Caracteres() {
        assertThat(errores("ñ".repeat(36) + "1")).containsExactly("no puede superar los 72 bytes");
    }

    @Test
    void sinNumeroOSinLetraSeRechaza() {
        assertThat(errores("abcdefgh")).containsExactly("debe tener al menos una letra y un número");
        assertThat(errores("12345678")).containsExactly("debe tener al menos una letra y un número");
        assertThat(errores("789456"))
                .containsExactly("debe tener al menos una letra y un número", "debe tener entre 8 y 72 caracteres");
    }

    @ParameterizedTest
    @NullAndEmptySource
    @ValueSource(strings = "   ")
    void unaPasswordFaltanteEsObligatoria(String password) {
        assertThat(errores(password)).contains("es obligatoria");
    }

    private static List<String> errores(String password) {
        return validator.validate(new Pedido(password)).stream()
                .map(ConstraintViolation::getMessage)
                .sorted()
                .toList();
    }
}
