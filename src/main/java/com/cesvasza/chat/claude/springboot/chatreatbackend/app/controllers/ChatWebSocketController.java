package com.cesvasza.chat.claude.springboot.chatreatbackend.app.controllers;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ConnectedUserDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ErrorMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.JoinRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.SendMessageRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.exceptions.ChatException;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ChatMessageService;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ConnectedUserService;
import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.handler.annotation.SendTo;
import org.springframework.messaging.handler.annotation.support.MethodArgumentNotValidException;
import org.springframework.messaging.simp.SimpMessageHeaderAccessor;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

/**
 * Endpoints STOMP del chat. El cliente envía a {@code /app/chat.join} y {@code /app/chat.send}.
 */
@Controller
public class ChatWebSocketController {

    static final String USERNAME_ATTR = "username";

    private final ChatMessageService messageService;
    private final ConnectedUserService userService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatWebSocketController(ChatMessageService messageService, ConnectedUserService userService,
            SimpMessagingTemplate messagingTemplate) {
        this.messageService = messageService;
        this.userService = userService;
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Une la sesión al chat: confirma solo a este cliente en {@code /user/queue/joined} y publica la lista
     * actualizada de usuarios conectados en {@code /topic/users}.
     */
    @MessageMapping("/chat.join")
    @SendToUser(destinations = "/queue/joined", broadcast = false)
    public ConnectedUserDto join(@Payload @Valid JoinRequest request, SimpMessageHeaderAccessor headers) {
        ConnectedUserDto joined = userService.join(headers.getSessionId(), request.username());
        sessionAttributes(headers).put(USERNAME_ATTR, joined.username());
        messagingTemplate.convertAndSend("/topic/users", userService.list());
        return joined;
    }

    /** Guarda el mensaje y lo reenvía a todos los suscriptores de /topic/messages. */
    @MessageMapping("/chat.send")
    @SendTo("/topic/messages")
    public ChatMessageDto send(@Payload @Valid SendMessageRequest request, SimpMessageHeaderAccessor headers) {
        Object username = sessionAttributes(headers).get(USERNAME_ATTR);
        if (username == null) {
            throw new ChatException("Debes unirte al chat (/app/chat.join) antes de enviar mensajes");
        }
        return messageService.save(username.toString(), request.content());
    }

    @MessageExceptionHandler(ChatException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ErrorMessageDto handleChatError(ChatException ex) {
        return new ErrorMessageDto(ex.getMessage());
    }

    @MessageExceptionHandler(MethodArgumentNotValidException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ErrorMessageDto handleValidationError(MethodArgumentNotValidException ex) {
        return new ErrorMessageDto("Mensaje inválido: revisa los campos enviados");
    }

    private static Map<String, Object> sessionAttributes(SimpMessageHeaderAccessor headers) {
        Map<String, Object> attributes = headers.getSessionAttributes();
        if (attributes == null) {
            throw new IllegalStateException("La sesión WebSocket no tiene atributos");
        }
        return attributes;
    }
}
