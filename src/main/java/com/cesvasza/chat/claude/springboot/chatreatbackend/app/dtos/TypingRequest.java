package com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos;

import jakarta.validation.constraints.NotNull;

/**
 * Payload que el cliente envía a {@code /app/chat.typing}: {@code true} mientras escribe y {@code false} al
 * parar o enviar. El username sale de la sesión, no del payload.
 */
public record TypingRequest(@NotNull Boolean typing) {
}
