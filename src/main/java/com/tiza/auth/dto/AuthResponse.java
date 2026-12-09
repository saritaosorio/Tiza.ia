package com.tiza.auth.dto;

public record AuthResponse(
        String token,
        String tokenType,
        String email,
        String institucion,
        String rol,
        String plan) {

    public static final String BEARER = "Bearer";

    public static AuthResponse bearer(String token, String email, String institucion, String rol, String plan) {
        return new AuthResponse(token, BEARER, email, institucion, rol, plan);
    }
}
