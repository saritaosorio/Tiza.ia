package com.tiza.consulta;

/**
 * El token JWT es válido pero su usuario ya no existe (por ejemplo, tras reiniciar la
 * base H2 en memoria). Se traduce a 401 para que el cliente vuelva a iniciar sesión.
 */
public class SesionInvalidaException extends RuntimeException {

    public SesionInvalidaException() {
        super("La sesión ya no es válida. Inicie sesión de nuevo.");
    }
}
