package com.tiza.config;

import java.time.Duration;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;

/**
 * Propiedades de conexión con la API de Google Gemini (prefijo {@code tiza.gemini}).
 */
@ConfigurationProperties(prefix = "tiza.gemini")
public record GeminiProperties(
        String apiKey,
        @DefaultValue("https://generativelanguage.googleapis.com/v1beta") String baseUrl,
        @DefaultValue("gemini-2.5-flash") String model,
        @DefaultValue("0.3") Double temperature,
        @DefaultValue("2048") Integer maxOutputTokens,
        @DefaultValue("10s") Duration connectTimeout,
        @DefaultValue("60s") Duration readTimeout,
        String systemInstruction) {

    public boolean hasApiKey() {
        return apiKey != null && !apiKey.isBlank();
    }
}
