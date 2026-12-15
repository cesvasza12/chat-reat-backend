package com.cesvasza.chat.claude.springboot.chatreatbackend.app.controllers;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ConnectedUserService;
import org.springframework.context.event.EventListener;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

/**
 * Al cerrarse una sesión WebSocket quita al usuario y publica la lista actualizada en /topic/users.
 */
@Component
public class WebSocketEventListener {

    private final ConnectedUserService userService;
    private final SimpMessagingTemplate messagingTemplate;

    public WebSocketEventListener(ConnectedUserService userService, SimpMessagingTemplate messagingTemplate) {
        this.userService = userService;
        this.messagingTemplate = messagingTemplate;
    }

    @EventListener
    public void onDisconnect(SessionDisconnectEvent event) {
        if (userService.leave(event.getSessionId())) {
            messagingTemplate.convertAndSend("/topic/users", userService.list());
        }
    }
}
