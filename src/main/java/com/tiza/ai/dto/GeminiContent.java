package com.tiza.ai.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Un turno de conversación de Gemini. {@code role} es "user" o "model";
 * en {@code systemInstruction} se omite.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
@JsonIgnoreProperties(ignoreUnknown = true)
public record GeminiContent(String role, List<Part> parts) {

    public static final String ROLE_USER = "user";
    public static final String ROLE_MODEL = "model";

    public static GeminiContent user(String text) {
        return new GeminiContent(ROLE_USER, List.of(new Part(text)));
    }

    public static GeminiContent model(String text) {
        return new GeminiContent(ROLE_MODEL, List.of(new Part(text)));
    }

    public static GeminiContent system(String text) {
        return new GeminiContent(null, List.of(new Part(text)));
    }

    @JsonInclude(JsonInclude.Include.NON_NULL)
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Part(String text) {
    }
}
