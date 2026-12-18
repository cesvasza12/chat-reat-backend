package com.cesvasza.chat.claude.springboot.chatreatbackend.app.controllers;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ConnectedUserDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ErrorMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.JoinRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.SendMessageRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.TypingDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.TypingRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.exceptions.ChatException;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ChatEventService;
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
 * Endpoints STOMP del chat. El cliente envía a {@code /app/chat.join}, {@code /app/chat.send} y
 * {@code /app/chat.typing}.
 */
@Controller
public class ChatWebSocketController {

    static final String USERNAME_ATTR = "username";

    private final ChatMessageService messageService;
    private final ConnectedUserService userService;
    private final ChatEventService eventService;
    private final SimpMessagingTemplate messagingTemplate;

    public ChatWebSocketController(ChatMessageService messageService, ConnectedUserService userService,
            ChatEventService eventService, SimpMessagingTemplate messagingTemplate) {
        this.messageService = messageService;
        this.userService = userService;
        this.eventService = eventService;
        this.messagingTemplate = messagingTemplate;
    }

    /**
     * Une la sesión al chat: confirma solo a este cliente en {@code /user/queue/joined}, publica la lista
     * actualizada de usuarios conectados en {@code /topic/users} y avisa a todos en {@code /topic/events}
     * (p. ej. "Pedro se ha conectado al chat").
     */
    @MessageMapping("/chat.join")
    @SendToUser(destinations = "/queue/joined", broadcast = false)
    public ConnectedUserDto join(@Payload @Valid JoinRequest request, SimpMessageHeaderAccessor headers) {
        Map<String, Object> attributes = sessionAttributes(headers);
        // Si la sesión ya se había unido (join repetido), no se vuelve a anunciar.
        boolean firstJoin = !attributes.containsKey(USERNAME_ATTR);
        ConnectedUserDto joined = userService.join(headers.getSessionId(), request.username());
        attributes.put(USERNAME_ATTR, joined.username());
        messagingTemplate.convertAndSend("/topic/users", userService.list());
        if (firstJoin) {
            messagingTemplate.convertAndSend("/topic/events", eventService.joined(joined.username()));
        }
        return joined;
    }

    /** Guarda el mensaje y lo reenvía a todos los suscriptores de /topic/messages. */
    @MessageMapping("/chat.send")
    @SendTo("/topic/messages")
    public ChatMessageDto send(@Payload @Valid SendMessageRequest request, SimpMessageHeaderAccessor headers) {
        return messageService.save(joinedUsername(headers), request.content());
    }

    /**
     * Reenvía a todos en {@code /topic/typing} que este usuario está (o ha dejado de estar) escribiendo.
     * El propio emisor también lo recibe; el cliente debe ignorar su propio nombre.
     */
    @MessageMapping("/chat.typing")
    @SendTo("/topic/typing")
    public TypingDto typing(@Payload @Valid TypingRequest request, SimpMessageHeaderAccessor headers) {
        return eventService.typing(joinedUsername(headers), request.typing());
    }

    /** Username guardado en la sesión al unirse. Sin join previo lanza {@link ChatException}. */
    private static String joinedUsername(SimpMessageHeaderAccessor headers) {
        Object username = sessionAttributes(headers).get(USERNAME_ATTR);
        if (username == null) {
            throw new ChatException("Debes unirte al chat (/app/chat.join) antes de enviar mensajes");
        }
        return username.toString();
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
