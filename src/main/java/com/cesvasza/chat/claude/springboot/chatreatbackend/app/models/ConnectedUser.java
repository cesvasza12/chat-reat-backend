package com.cesvasza.chat.claude.springboot.chatreatbackend.app.models;

import java.time.Instant;

/**
 * Usuario conectado por WebSocket. Es estado de la conexión, se guarda solo en memoria (no es entidad JPA).
 */
public record ConnectedUser(String sessionId, String username, Instant connectedAt) {
}
