package com.tiza.ai;

/**
 * Error al comunicarse con Gemini o al interpretar su respuesta.
 */
public class GeminiException extends RuntimeException {

    public GeminiException(String message) {
        super(message);
    }

    public GeminiException(String message, Throwable cause) {
        super(message, cause);
    }
}
