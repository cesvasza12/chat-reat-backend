package com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos;

import java.time.Instant;

/**
 * Aviso del sistema que el servidor publica en {@code /topic/events} cuando un usuario entra o sale del chat
 * (p. ej. "Pedro se ha conectado al chat"). No se guarda en la base de datos.
 * {@code occurredAt} es la hora del servidor (ISO-8601 en JSON).
 */
public record ChatEventDto(Type type, String username, String message, Instant occurredAt) {

    public enum Type {
        JOINED,
        LEFT
    }
}
