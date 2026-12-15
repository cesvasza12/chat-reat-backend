package com.cesvasza.chat.claude.springboot.chatreatbackend.app.mappers;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.models.ChatMessage;
import java.time.Instant;
import org.springframework.stereotype.Component;

@Component
public class ChatMessageMapper {

    public ChatMessageDto toDto(ChatMessage entity) {
        return new ChatMessageDto(entity.getId(), entity.getUsername(), entity.getContent(), entity.getSentAt());
    }

    public ChatMessage toEntity(String username, String content, Instant sentAt) {
        return new ChatMessage(username, content.strip(), sentAt);
    }
}
