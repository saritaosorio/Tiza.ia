package com.tiza.security.crypto;

/**
 * Fallo al cifrar o descifrar. En el descifrado indica clave incorrecta, dato
 * manipulado (etiqueta GCM inválida) o valor que no tiene el formato esperado.
 */
public class EncryptionException extends RuntimeException {

    public EncryptionException(String message) {
        super(message);
    }

    public EncryptionException(String message, Throwable cause) {
        super(message, cause);
    }
}
