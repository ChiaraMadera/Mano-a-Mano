package com.chiaramadera.manoamano.exception;

import jakarta.servlet.http.HttpServletRequest;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.context.request.ServletWebRequest;
import org.springframework.web.context.request.WebRequest;
import org.springframework.web.servlet.mvc.method.annotation.ResponseEntityExceptionHandler;

/**
 * Traduce toda excepción al formato {@link ApiError}.
 *
 * <p>Extiende {@link ResponseEntityExceptionHandler} para que los errores propios de Spring MVC
 * (404, 405, 415, JSON malformado) conserven su código HTTP en vez de caer en el 500 genérico.
 */
@RestControllerAdvice
public class GlobalExceptionHandler extends ResponseEntityExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AccessDeniedException.class)
    ResponseEntity<ApiError> handleAccessDenied(AccessDeniedException ex, HttpServletRequest request) {
        return respuesta(HttpStatus.FORBIDDEN, "ACCESO_DENEGADO",
                "No tenés permiso para realizar esta acción", request.getRequestURI());
    }

    @ExceptionHandler(Exception.class)
    ResponseEntity<ApiError> handleInesperado(Exception ex, HttpServletRequest request) {
        log.error("Error inesperado en {}", request.getRequestURI(), ex);
        return respuesta(HttpStatus.INTERNAL_SERVER_ERROR, "ERROR_INTERNO",
                "Ocurrió un error inesperado", request.getRequestURI());
    }

    @Override
    protected ResponseEntity<Object> handleExceptionInternal(Exception ex, Object body, HttpHeaders headers,
            HttpStatusCode statusCode, WebRequest request) {
        String path = ((ServletWebRequest) request).getRequest().getRequestURI();
        ApiError error = switch (ex) {
            case MethodArgumentNotValidException invalido -> ApiError.of(statusCode.value(),
                    "DATOS_INVALIDOS", camposInvalidos(invalido), path);
            case HttpMessageNotReadableException ignorado -> ApiError.of(statusCode.value(),
                    "SOLICITUD_INVALIDA", "El cuerpo de la solicitud no es un JSON válido", path);
            default -> ApiError.of(statusCode.value(), codigo(statusCode), mensaje(statusCode), path);
        };
        return ResponseEntity.status(statusCode).headers(headers).body(error);
    }

    private static String camposInvalidos(MethodArgumentNotValidException ex) {
        return ex.getBindingResult().getFieldErrors().stream()
                .map(campo -> campo.getField() + ": " + campo.getDefaultMessage())
                .collect(Collectors.joining("; "));
    }

    private static String codigo(HttpStatusCode status) {
        return switch (status.value()) {
            case 400 -> "SOLICITUD_INVALIDA";
            case 404 -> "RECURSO_NO_ENCONTRADO";
            case 405 -> "METODO_NO_PERMITIDO";
            case 406 -> "FORMATO_NO_ACEPTABLE";
            case 415 -> "TIPO_NO_SOPORTADO";
            default -> status.is5xxServerError() ? "ERROR_INTERNO" : "SOLICITUD_INVALIDA";
        };
    }

    private static String mensaje(HttpStatusCode status) {
        return switch (status.value()) {
            case 404 -> "El recurso no existe";
            case 405 -> "Método HTTP no permitido para este recurso";
            case 406 -> "No se puede responder en el formato pedido";
            case 415 -> "Tipo de contenido no soportado";
            default -> status.is5xxServerError() ? "Ocurrió un error inesperado" : "La solicitud no es válida";
        };
    }

    private static ResponseEntity<ApiError> respuesta(HttpStatus status, String error, String mensaje, String path) {
        return ResponseEntity.status(status).body(ApiError.of(status.value(), error, mensaje, path));
    }
}
