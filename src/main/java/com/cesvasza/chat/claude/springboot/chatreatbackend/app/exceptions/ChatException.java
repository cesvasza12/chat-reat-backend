package com.cesvasza.chat.claude.springboot.chatreatbackend.app.exceptions;

/**
 * Error de negocio del chat (nombre en uso, enviar sin haberse unido...). Se devuelve solo al cliente
 * que lo provocó, en {@code /user/queue/errors}.
 */
public class ChatException extends RuntimeException {

    public ChatException(String message) {
        super(message);
    }
}
