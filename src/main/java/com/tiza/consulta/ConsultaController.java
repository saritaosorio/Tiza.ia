package com.tiza.consulta;

import java.util.List;

import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import com.tiza.consulta.dto.ChatRequest;
import com.tiza.consulta.dto.ConsultaResponse;

import jakarta.validation.Valid;

/**
 * Endpoints del chat jurídico. Ambos exigen JWT; el email del usuario es el
 * {@code sub} del token ({@link Authentication#getName()}).
 */
@RestController
public class ConsultaController {

    private final ConsultaService consultaService;

    public ConsultaController(ConsultaService consultaService) {
        this.consultaService = consultaService;
    }

    /** Procesa una consulta legal con Gemini y la guarda en el historial. */
    @PostMapping("/api/chat")
    public ConsultaResponse chat(@Valid @RequestBody ChatRequest request, Authentication authentication) {
        return consultaService.crear(authentication.getName(), request.prompt());
    }

    /** Historial de consultas del usuario autenticado (orden descendente por fecha). */
    @GetMapping("/api/consultas")
    public List<ConsultaResponse> consultas(Authentication authentication) {
        return consultaService.historial(authentication.getName());
    }
}
