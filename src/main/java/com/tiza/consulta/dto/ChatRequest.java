package com.tiza.consulta.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Cuerpo de {@code POST /api/chat}.
 */
public record ChatRequest(
        @NotBlank(message = "La consulta no puede estar vacía")
        @Size(max = 8000, message = "La consulta no puede superar 8000 caracteres")
        String prompt) {
}
