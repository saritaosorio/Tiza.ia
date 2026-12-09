package com.tiza.security;

import java.nio.charset.StandardCharsets;
import java.util.Date;

import javax.crypto.SecretKey;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;

/**
 * Emite y valida tokens JWT firmados con HMAC-SHA256.
 * <p>
 * Claims: {@code sub} = email, {@code rol}, {@code plan}, {@code iat} y {@code exp}.
 */
@Component
public class JwtTokenProvider {

    public static final String CLAIM_ROL = "rol";
    public static final String CLAIM_PLAN = "plan";

    private static final int MIN_SECRET_BYTES = 32; // 256 bits, exigido por HS256

    private static final Logger log = LoggerFactory.getLogger(JwtTokenProvider.class);

    private final SecretKey key;
    private final long expirationMs;

    public JwtTokenProvider(JwtProperties properties) {
        String secret = properties.secret();
        if (secret == null || secret.getBytes(StandardCharsets.UTF_8).length < MIN_SECRET_BYTES) {
            throw new IllegalStateException(
                    "jwt.secret debe tener al menos " + MIN_SECRET_BYTES + " bytes (256 bits). "
                            + "Defina la variable de entorno JWT_SECRET.");
        }
        if (properties.expirationMs() <= 0) {
            throw new IllegalStateException("jwt.expiration-ms debe ser mayor que 0");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = properties.expirationMs();
    }

    /** Genera un token firmado para el usuario indicado. */
    public String generateToken(String email, String rol, String plan) {
        Date now = new Date();
        Date expiration = new Date(now.getTime() + expirationMs);
        return Jwts.builder()
                .subject(email)
                .claim(CLAIM_ROL, rol)
                .claim(CLAIM_PLAN, plan)
                .issuedAt(now)
                .expiration(expiration)
                .signWith(key, Jwts.SIG.HS256)
                .compact();
    }

    /**
     * Indica si el token es válido: firma correcta, bien formado y no expirado.
     * Nunca lanza excepciones; los motivos de rechazo se registran en DEBUG.
     */
    public boolean validateToken(String token) {
        if (token == null || token.isBlank()) {
            return false;
        }
        try {
            parseClaims(token);
            return true;
        } catch (ExpiredJwtException e) {
            log.debug("JWT rechazado: expirado");
        } catch (SignatureException e) {
            log.debug("JWT rechazado: firma inválida");
        } catch (MalformedJwtException e) {
            log.debug("JWT rechazado: mal formado");
        } catch (UnsupportedJwtException e) {
            log.debug("JWT rechazado: formato no soportado");
        } catch (JwtException | IllegalArgumentException e) {
            log.debug("JWT rechazado: {}", e.getClass().getSimpleName());
        }
        return false;
    }

    /** Extrae el email (subject). Lanza {@link JwtException} si el token no es válido. */
    public String getEmailFromToken(String token) {
        return parseClaims(token).getSubject();
    }

    /** Devuelve todos los claims verificados. Lanza {@link JwtException} si el token no es válido. */
    public Claims getClaims(String token) {
        return parseClaims(token);
    }

    public long getExpirationMs() {
        return expirationMs;
    }

    private Claims parseClaims(String token) {
        return Jwts.parser()
                .verifyWith(key)
                .build()
                .parseSignedClaims(token)
                .getPayload();
    }
}
