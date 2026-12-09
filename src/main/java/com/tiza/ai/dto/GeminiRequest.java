package com.tiza.ai.dto;

import java.util.List;

import com.fasterxml.jackson.annotation.JsonInclude;

/**
 * Cuerpo de la petición a {@code POST /v1beta/models/{model}:generateContent}.
 */
@JsonInclude(JsonInclude.Include.NON_NULL)
public record GeminiRequest(
        List<GeminiContent> contents,
        GeminiContent systemInstruction,
        GenerationConfig generationConfig) {

    @JsonInclude(JsonInclude.Include.NON_NULL)
    public record GenerationConfig(Double temperature, Integer maxOutputTokens) {
    }
}
