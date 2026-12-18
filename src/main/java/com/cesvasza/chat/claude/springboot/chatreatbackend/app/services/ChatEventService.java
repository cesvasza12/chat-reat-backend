package com.cesvasza.chat.claude.springboot.chatreatbackend.app.services;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatEventDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatEventDto.Type;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.TypingDto;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.stereotype.Service;

/**
 * Crea los avisos de entrada y salida de usuarios. Los textos se definen aquí, en un solo lugar,
 * para que todos los clientes muestren lo mismo.
 */
@Service
public class ChatEventService {

    public ChatEventDto joined(String username) {
        return create(Type.JOINED, username, username + " se ha conectado al chat");
    }

    public ChatEventDto left(String username) {
        return create(Type.LEFT, username, username + " ha salido del chat");
    }

    /** Estado "escribiendo" de un usuario, listo para publicar en {@code /topic/typing}. */
    public TypingDto typing(String username, boolean typing) {
        return new TypingDto(username, typing);
    }

    /** La hora se trunca a milisegundos, igual que {@code sentAt} de los mensajes, para ordenarlos juntos. */
    private static ChatEventDto create(Type type, String username, String message) {
        return new ChatEventDto(type, username, message, Instant.now().truncatedTo(ChronoUnit.MILLIS));
    }
}
