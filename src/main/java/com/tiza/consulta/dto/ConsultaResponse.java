package com.tiza.consulta.dto;

import java.time.LocalDateTime;

import com.tiza.model.entity.Consulta;

/**
 * Representación pública de una consulta. Nunca expone la entidad (ni su usuario LAZY).
 */
public record ConsultaResponse(
        Long id,
        String prompt,
        String respuesta,
        LocalDateTime fechaCreacion) {

    public static ConsultaResponse from(Consulta consulta) {
        return new ConsultaResponse(
                consulta.getId(),
                consulta.getPrompt(),
                consulta.getRespuesta(),
                consulta.getFechaCreacion());
    }
}
