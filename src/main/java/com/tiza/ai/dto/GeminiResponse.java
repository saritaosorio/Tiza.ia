package com.tiza.ai.dto;

import java.util.List;
import java.util.Objects;
import java.util.stream.Collectors;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

/**
 * Respuesta de {@code generateContent}. Solo se mapean los campos que usa Tiza.ia.
 */
@JsonIgnoreProperties(ignoreUnknown = true)
public record GeminiResponse(
        List<Candidate> candidates,
        UsageMetadata usageMetadata,
        PromptFeedback promptFeedback) {

    /**
     * Concatena el texto de todas las partes del primer candidato, o {@code null}
     * si Gemini no devolvió contenido (por ejemplo, por un bloqueo de seguridad).
     */
    public String firstText() {
        if (candidates == null || candidates.isEmpty()) {
            return null;
        }
        GeminiContent content = candidates.get(0).content();
        if (content == null || content.parts() == null || content.parts().isEmpty()) {
            return null;
        }
        String text = content.parts().stream()
                .map(GeminiContent.Part::text)
                .filter(Objects::nonNull)
                .collect(Collectors.joining());
        return text.isEmpty() ? null : text;
    }

    public String firstFinishReason() {
        return (candidates == null || candidates.isEmpty()) ? null : candidates.get(0).finishReason();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Candidate(GeminiContent content, String finishReason) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record UsageMetadata(Integer promptTokenCount, Integer candidatesTokenCount, Integer totalTokenCount) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record PromptFeedback(String blockReason) {
    }
}
