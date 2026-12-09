package com.tiza.security;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

import io.jsonwebtoken.Claims;

class JwtTokenProviderTest {

    private static final String SECRET = "test-secret-key-with-at-least-32-bytes-of-length!!";
    private static final String OTHER_SECRET = "another-secret-key-with-at-least-32-bytes-length!!";

    private final JwtTokenProvider provider = new JwtTokenProvider(new JwtProperties(SECRET, 60_000));

    @Test
    void generatedTokenIsValidAndCarriesClaims() {
        String token = provider.generateToken("rector@ie.edu.co", "ROLE_USER", "BASICO");

        assertThat(provider.validateToken(token)).isTrue();
        assertThat(provider.getEmailFromToken(token)).isEqualTo("rector@ie.edu.co");

        Claims claims = provider.getClaims(token);
        assertThat(claims.get(JwtTokenProvider.CLAIM_ROL, String.class)).isEqualTo("ROLE_USER");
        assertThat(claims.get(JwtTokenProvider.CLAIM_PLAN, String.class)).isEqualTo("BASICO");
        assertThat(claims.getExpiration().getTime() - claims.getIssuedAt().getTime()).isEqualTo(60_000);
        assertThat(token.split("\\.")).hasSize(3);
    }

    @Test
    void expiredTokenIsRejected() throws InterruptedException {
        JwtTokenProvider shortLived = new JwtTokenProvider(new JwtProperties(SECRET, 1));
        String token = shortLived.generateToken("a@ie.edu.co", "ROLE_USER", "BASICO");
        Thread.sleep(1_100); // JWT trabaja con precisión de segundos

        assertThat(shortLived.validateToken(token)).isFalse();
    }

    @Test
    void tokenSignedWithAnotherKeyIsRejected() {
        JwtTokenProvider other = new JwtTokenProvider(new JwtProperties(OTHER_SECRET, 60_000));
        String foreignToken = other.generateToken("a@ie.edu.co", "ROLE_ADMIN", "AVANZADO");

        assertThat(provider.validateToken(foreignToken)).isFalse();
    }

    @Test
    void tamperedPayloadIsRejected() {
        String token = provider.generateToken("a@ie.edu.co", "ROLE_USER", "BASICO");
        String[] parts = token.split("\\.");
        // Payload alterado ({"sub":"x","rol":"ROLE_ADMIN"}) con la firma original
        String forgedPayload = java.util.Base64.getUrlEncoder().withoutPadding()
                .encodeToString("{\"sub\":\"x\",\"rol\":\"ROLE_ADMIN\"}".getBytes());
        String tampered = parts[0] + "." + forgedPayload + "." + parts[2];

        assertThat(provider.validateToken(tampered)).isFalse();
    }

    @Test
    void malformedOrEmptyTokensAreRejected() {
        assertThat(provider.validateToken("esto-no-es-un-jwt")).isFalse();
        assertThat(provider.validateToken("a.b.c")).isFalse();
        assertThat(provider.validateToken("")).isFalse();
        assertThat(provider.validateToken(null)).isFalse();
    }

    @Test
    void shortSecretFailsFast() {
        assertThatThrownBy(() -> new JwtTokenProvider(new JwtProperties("demasiado-corta", 60_000)))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("JWT_SECRET");
        assertThatThrownBy(() -> new JwtTokenProvider(new JwtProperties(null, 60_000)))
                .isInstanceOf(IllegalStateException.class);
    }
}
