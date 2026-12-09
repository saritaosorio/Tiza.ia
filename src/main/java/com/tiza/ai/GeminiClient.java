package com.tiza.ai;

import java.nio.charset.StandardCharsets;
import java.util.List;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.http.MediaType;
import org.springframework.util.StreamUtils;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;

import com.tiza.ai.dto.GeminiContent;
import com.tiza.ai.dto.GeminiRequest;
import com.tiza.ai.dto.GeminiResponse;
import com.tiza.config.GeminiProperties;

/**
 * Cliente HTTP de la API Google Gemini (v1beta) basado en {@link RestClient}.
 * <p>
 * La clave se envía en la cabecera {@code x-goog-api-key} (no en la URL) para que
 * no quede registrada en logs de acceso ni trazas de error.
 */
public class GeminiClient {

    static final String API_KEY_HEADER = "x-goog-api-key";
    private static final int MAX_ERROR_BODY_CHARS = 500;

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final RestClient restClient;
    private final GeminiProperties properties;

    public GeminiClient(RestClient.Builder builder, GeminiProperties properties) {
        this.properties = properties;
        this.restClient = builder
                .baseUrl(properties.baseUrl())
                .defaultHeader(API_KEY_HEADER, properties.hasApiKey() ? properties.apiKey() : "")
                .build();
    }

    /** Envía un único prompt sin historial. */
    public String generate(String prompt) {
        return generate(List.of(GeminiContent.user(prompt)));
    }

    /**
     * Envía una conversación completa (turnos alternos user/model, terminando en user)
     * y devuelve el texto de la respuesta del modelo.
     */
    public String generate(List<GeminiContent> conversation) {
        if (!properties.hasApiKey()) {
            throw new GeminiException("GEMINI_API_KEY no está configurada");
        }
        if (conversation == null || conversation.isEmpty()) {
            throw new IllegalArgumentException("La conversación no puede estar vacía");
        }

        GeminiRequest request = new GeminiRequest(
                conversation,
                hasText(properties.systemInstruction()) ? GeminiContent.system(properties.systemInstruction()) : null,
                new GeminiRequest.GenerationConfig(properties.temperature(), properties.maxOutputTokens()));

        GeminiResponse response;
        try {
            response = restClient.post()
                    .uri("/models/{model}:generateContent", properties.model())
                    .contentType(MediaType.APPLICATION_JSON)
                    .accept(MediaType.APPLICATION_JSON)
                    .body(request)
                    .retrieve()
                    .onStatus(HttpStatusCode::isError, (req, res) -> {
                        String body = StreamUtils.copyToString(res.getBody(), StandardCharsets.UTF_8);
                        throw new GeminiException("Gemini respondió HTTP " + res.getStatusCode().value()
                                + ": " + truncate(body));
                    })
                    .body(GeminiResponse.class);
        } catch (ResourceAccessException e) {
            throw new GeminiException("No fue posible conectar con Gemini: " + e.getMessage(), e);
        }

        if (response == null) {
            throw new GeminiException("Gemini devolvió una respuesta vacía");
        }
        String text = response.firstText();
        if (text == null) {
            String reason = response.promptFeedback() != null && response.promptFeedback().blockReason() != null
                    ? "bloqueado: " + response.promptFeedback().blockReason()
                    : "finishReason=" + response.firstFinishReason();
            throw new GeminiException("Gemini no devolvió texto (" + reason + ")");
        }

        if (response.usageMetadata() != null) {
            log.debug("Gemini [{}] tokens: prompt={}, respuesta={}, total={}",
                    properties.model(),
                    response.usageMetadata().promptTokenCount(),
                    response.usageMetadata().candidatesTokenCount(),
                    response.usageMetadata().totalTokenCount());
        }
        return text;
    }

    public String model() {
        return properties.model();
    }

    private static boolean hasText(String s) {
        return s != null && !s.isBlank();
    }

    private static String truncate(String s) {
        return s.length() <= MAX_ERROR_BODY_CHARS ? s : s.substring(0, MAX_ERROR_BODY_CHARS) + "...";
    }
}
