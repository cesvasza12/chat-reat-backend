package com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos;

import java.time.Instant;

/**
 * Mensaje que el servidor publica en {@code /topic/messages} y devuelve en {@code GET /api/messages}.
 * {@code sentAt} es la hora asignada por el servidor (ISO-8601 en JSON).
 */
public record ChatMessageDto(Long id, String username, String content, Instant sentAt) {
}
