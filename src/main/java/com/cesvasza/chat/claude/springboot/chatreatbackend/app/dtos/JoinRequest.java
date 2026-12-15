package com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Payload que el cliente envía a {@code /app/chat.join} para entrar al chat con un nombre.
 */
public record JoinRequest(@NotBlank @Size(max = 30) String username) {
}
