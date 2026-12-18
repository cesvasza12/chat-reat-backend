package com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos;

/**
 * Estado "escribiendo" que el servidor publica en {@code /topic/typing}, p. ej.
 * {@code { "username": "Pedro", "typing": true }} -> "Pedro está escribiendo…". No se guarda: el cliente
 * debe hacer caducar el estado si deja de recibirlo (lo reenvía cada pocos segundos mientras escribe).
 */
public record TypingDto(String username, boolean typing) {
}
