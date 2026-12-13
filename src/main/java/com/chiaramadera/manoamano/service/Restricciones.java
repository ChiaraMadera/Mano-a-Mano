package com.chiaramadera.manoamano.service;

import org.hibernate.exception.ConstraintViolationException;

/** Identifica qué constraint de la base provocó una violación de integridad. */
final class Restricciones {

    /** Constraint UNIQUE de V1 sobre {@code usuario.email}. */
    static final String UK_USUARIO_EMAIL = "uk_usuario_email";

    private Restricciones() {
    }

    /** Recorre la cadena de causas buscando la violación de la constraint indicada. */
    static boolean viola(Throwable ex, String restriccion) {
        for (Throwable causa = ex; causa != null; causa = causa.getCause()) {
            if (causa instanceof ConstraintViolationException violacion
                    && restriccion.equalsIgnoreCase(violacion.getConstraintName())) {
                return true;
            }
            if (causa.getCause() == causa) {
                return false;
            }
        }
        return false;
    }
}
