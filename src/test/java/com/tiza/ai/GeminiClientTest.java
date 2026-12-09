package com.tiza.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.jsonPath;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import java.time.Duration;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import com.tiza.ai.dto.GeminiContent;
import com.tiza.config.GeminiProperties;

/**
 * Pruebas del cliente Gemini sin red: {@link MockRestServiceServer} intercepta las peticiones.
 */
class GeminiClientTest {

    private static final String BASE_URL = "https://generativelanguage.googleapis.com/v1beta";
    private static final String ENDPOINT = BASE_URL + "/models/gemini-test:generateContent";

    private static GeminiProperties props(String apiKey) {
        return new GeminiProperties(apiKey, BASE_URL, "gemini-test", 0.3, 1024,
                Duration.ofSeconds(5), Duration.ofSeconds(30), "Eres Tiza.ia");
    }

    @Test
    void generateSendsPromptAndReturnsText() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(builder, props("clave-de-prueba"));

        server.expect(requestTo(ENDPOINT))
                .andExpect(method(HttpMethod.POST))
                .andExpect(header("x-goog-api-key", "clave-de-prueba"))
                .andExpect(content().contentType(MediaType.APPLICATION_JSON))
                .andExpect(jsonPath("$.contents[0].role").value("user"))
                .andExpect(jsonPath("$.contents[0].parts[0].text").value("¿Qué es el manual de convivencia?"))
                .andExpect(jsonPath("$.systemInstruction.parts[0].text").value("Eres Tiza.ia"))
                .andExpect(jsonPath("$.systemInstruction.role").doesNotExist())
                .andExpect(jsonPath("$.generationConfig.maxOutputTokens").value(1024))
                .andRespond(withSuccess("""
                        {
                          "candidates": [{
                            "content": {"role": "model", "parts": [{"text": "Es el documento "}, {"text": "que regula..."}]},
                            "finishReason": "STOP"
                          }],
                          "usageMetadata": {"promptTokenCount": 10, "candidatesTokenCount": 5, "totalTokenCount": 15},
                          "modelVersion": "gemini-test"
                        }
                        """, MediaType.APPLICATION_JSON));

        String answer = client.generate("¿Qué es el manual de convivencia?");

        assertThat(answer).isEqualTo("Es el documento que regula...");
        server.verify();
    }

    @Test
    void generateSendsFullConversationHistory() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(builder, props("k"));

        server.expect(requestTo(ENDPOINT))
                .andExpect(jsonPath("$.contents.length()").value(3))
                .andExpect(jsonPath("$.contents[1].role").value("model"))
                .andExpect(jsonPath("$.contents[2].parts[0].text").value("¿Y en secundaria?"))
                .andRespond(withSuccess("""
                        {"candidates": [{"content": {"parts": [{"text": "Igual."}]}, "finishReason": "STOP"}]}
                        """, MediaType.APPLICATION_JSON));

        String answer = client.generate(List.of(
                GeminiContent.user("¿Cuál es la jornada escolar en primaria?"),
                GeminiContent.model("25 horas semanales."),
                GeminiContent.user("¿Y en secundaria?")));

        assertThat(answer).isEqualTo("Igual.");
        server.verify();
    }

    @Test
    void httpErrorIsWrappedInGeminiException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(builder, props("clave-invalida"));

        server.expect(requestTo(ENDPOINT))
                .andRespond(withStatus(HttpStatus.BAD_REQUEST)
                        .contentType(MediaType.APPLICATION_JSON)
                        .body("{\"error\": {\"message\": \"API key not valid\"}}"));

        assertThatThrownBy(() -> client.generate("hola"))
                .isInstanceOf(GeminiException.class)
                .hasMessageContaining("HTTP 400")
                .hasMessageContaining("API key not valid");
    }

    @Test
    void blockedPromptIsReportedAsGeminiException() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(builder, props("k"));

        server.expect(requestTo(ENDPOINT))
                .andRespond(withSuccess("{\"promptFeedback\": {\"blockReason\": \"SAFETY\"}}",
                        MediaType.APPLICATION_JSON));

        assertThatThrownBy(() -> client.generate("hola"))
                .isInstanceOf(GeminiException.class)
                .hasMessageContaining("SAFETY");
    }

    @Test
    void missingApiKeyFailsWithoutCallingGemini() {
        RestClient.Builder builder = RestClient.builder();
        MockRestServiceServer server = MockRestServiceServer.bindTo(builder).build();
        GeminiClient client = new GeminiClient(builder, props(""));

        assertThatThrownBy(() -> client.generate("hola"))
                .isInstanceOf(GeminiException.class)
                .hasMessageContaining("GEMINI_API_KEY");
        server.verify();
    }
}
