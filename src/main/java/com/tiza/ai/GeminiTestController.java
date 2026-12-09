package com.tiza.ai;

import java.util.Map;

import org.springframework.context.annotation.Profile;
import org.springframework.http.HttpStatus;
import org.springframework.http.ProblemDetail;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Endpoint de prueba (solo fuera de producción) para verificar la integración con Gemini.
 * El endpoint definitivo {@code /api/chat}, con memoria de conversación, llega en hitos posteriores.
 */
@RestController
@RequestMapping("/api/dev/gemini")
@Profile("!prod")
public class GeminiTestController {

    private final GeminiClient geminiClient;

    public GeminiTestController(GeminiClient geminiClient) {
        this.geminiClient = geminiClient;
    }

    @PostMapping
    public Map<String, String> ask(@Valid @RequestBody PromptRequest request) {
        String answer = geminiClient.generate(request.prompt());
        return Map.of("model", geminiClient.model(), "answer", answer);
    }

    @ExceptionHandler(GeminiException.class)
    public ProblemDetail handleGeminiError(GeminiException e) {
        ProblemDetail problem = ProblemDetail.forStatusAndDetail(HttpStatus.BAD_GATEWAY, e.getMessage());
        problem.setTitle("Error del proveedor de IA");
        return problem;
    }

    public record PromptRequest(@NotBlank @Size(max = 8000) String prompt) {
    }
}
