package com.cesvasza.chat.claude.springboot.chatreatbackend.app.controllers;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ChatEventService;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ConnectedUserService;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Al cerrarse una sesión WebSocket quita al usuario, publica la lista actualizada en /topic/users
 * y avisa en /topic/events de que ha salido del chat.
 */
@Component
public class WebSocketEventListener {

    private final ConnectedUserService userService;
    private final ChatEventService eventService;
    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketEventListener(ConnectedUserService userService, ChatEventService eventService,
            SimpMessagingTemplate messagingTemplate) {
        this.userService = userService;
        this.eventService = eventService;
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        // Solo si la sesión se había unido: una conexión que nunca hizo join no genera aviso.
        userService.leave(event.getSessionId()).ifPresent(user -> {
            messagingTemplate.convertAndSend("/topic/users", userService.list());
            messagingTemplate.convertAndSend("/topic/events", eventService.left(user.username()));
        });
    }
}
