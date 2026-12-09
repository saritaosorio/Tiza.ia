package com.tiza.security.crypto;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Propiedades de cifrado en reposo (prefijo {@code app.security.encryption}).
 *
 * @param masterKey clave maestra AES-256. Se acepta en Base64 (32 bytes decodificados,
 *                  p. ej. {@code openssl rand -base64 32}) o como texto de exactamente
 *                  32 bytes en UTF-8.
 */
@ConfigurationProperties(prefix = "app.security.encryption")
public record EncryptionProperties(String masterKey) {
}
