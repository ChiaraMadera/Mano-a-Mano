package com.chiaramadera.manoamano.exception;

/**
 * Error de negocio del catálogo; {@link GlobalExceptionHandler} lo traduce a {@link ApiError}
 * con el status, el código y el mensaje de {@link ErrorNegocio}.
 */
public class NegocioException extends RuntimeException {

    private final ErrorNegocio error;

    public NegocioException(ErrorNegocio error) {
        super(error.mensaje());
        this.error = error;
    }

    public NegocioException(ErrorNegocio error, Throwable causa) {
        super(error.mensaje(), causa);
        this.error = error;
    }

    public ErrorNegocio getError() {
        return error;
    }
}
