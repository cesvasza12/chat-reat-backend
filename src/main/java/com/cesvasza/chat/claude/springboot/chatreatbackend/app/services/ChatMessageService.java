package com.cesvasza.chat.claude.springboot.chatreatbackend.app.services;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.mappers.ChatMessageMapper;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.repositories.ChatMessageRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Transactional(readOnly = true)
public class ChatMessageService {

    private final ChatMessageRepository repository;
    private final ChatMessageMapper mapper;

    public ChatMessageService(ChatMessageRepository repository, ChatMessageMapper mapper) {
        this.repository = repository;
        this.mapper = mapper;
    }

    /**
     * Guarda el mensaje con la hora del servidor y lo devuelve listo para publicar.
     * La hora se trunca a milisegundos, la precisión que usa {@code Date} en el frontend.
     */
    @Transactional
    public ChatMessageDto save(String username, String content) {
        Instant sentAt = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        return mapper.toDto(repository.save(mapper.toEntity(username, content, sentAt)));
    }

    /** Últimos 50 mensajes en orden cronológico (el más antiguo primero). */
    public List<ChatMessageDto> recent() {
        return repository.findTop50ByOrderBySentAtDescIdDesc().reversed().stream()
                .map(mapper::toDto)
                .toList();
    }
}
