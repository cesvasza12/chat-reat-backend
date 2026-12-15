package com.cesvasza.chat.claude.springboot.chatreatbackend.app.controllers;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ConnectedUserDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ChatMessageService;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ConnectedUserService;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Consultas REST para el estado inicial del chat (historial y usuarios conectados).
 * Los mensajes nuevos llegan en tiempo real por WebSocket.
 */
@RestController
@RequestMapping("/api")
public class ChatRestController {

    private final ChatMessageService messageService;
    private final ConnectedUserService userService;

    public ChatRestController(ChatMessageService messageService, ConnectedUserService userService) {
        this.messageService = messageService;
        this.userService = userService;
    }

    @GetMapping("/messages")
    public List<ChatMessageDto> messages() {
        return messageService.recent();
    }

    @GetMapping("/users")
    public List<ConnectedUserDto> users() {
        return userService.list();
    }
}
