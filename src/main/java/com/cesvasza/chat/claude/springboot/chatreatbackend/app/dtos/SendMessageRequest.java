package com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload que el cliente envía a {@code /app/chat.send}. El username sale de la sesión, no del payload,
 * para que un cliente no pueda escribir en nombre de otro.
 */
public record SendMessageRequest(@NotBlank @Size(max = 1000) String content) {
}
