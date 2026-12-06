package com.canchas.web.service;

/**
 * Fallo al entregar el correo de recuperación. El mensaje es siempre genérico:
 * nunca contiene la clave de la API, el token, el destinatario ni el cuerpo del correo.
 */
public class PasswordResetEmailException extends RuntimeException {
    private final String failureType;
    private final Integer httpStatus;

    public PasswordResetEmailException(String message, String failureType, Integer httpStatus) {
        // Sin causa encadenada: las excepciones HTTP pueden incluir el cuerpo de respuesta.
        super(message, null, false, false);
        this.failureType = failureType;
        this.httpStatus = httpStatus;
    }

    /** Nombre de la clase de la excepción original (o del motivo, si no hubo excepción). */
    public String getFailureType() {
        return failureType;
    }

    /** Código HTTP devuelto por el proveedor, o {@code null} si no hubo respuesta. */
    public Integer getHttpStatus() {
        return httpStatus;
    }
}
