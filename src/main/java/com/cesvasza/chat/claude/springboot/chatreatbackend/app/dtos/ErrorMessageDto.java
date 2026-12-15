package com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos;

/**
 * Error que se envía solo al cliente que lo provocó, en {@code /user/queue/errors}.
 */
public record ErrorMessageDto(String error) {
}
