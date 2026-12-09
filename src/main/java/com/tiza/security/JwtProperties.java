package com.tiza.security;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propiedades JWT (prefijo {@code jwt}).
 *
 * @param secret       clave HMAC-SHA256 en texto; mínimo 32 bytes en UTF-8 (256 bits)
 * @param expirationMs vigencia del token en milisegundos (por defecto 24 horas)
 */
@ConfigurationProperties(prefix = "jwt")
public record JwtProperties(
        String secret,
        @DefaultValue("86400000") long expirationMs) {
}
