package com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos;

import java.time.Instant;

/**
 * Usuario conectado, tal como se publica en {@code /topic/users} y en {@code GET /api/users}.
 * El id de sesión WebSocket no se expone.
 */
public record ConnectedUserDto(String username, Instant connectedAt) {
}
