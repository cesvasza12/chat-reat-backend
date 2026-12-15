package com.cesvasza.chat.claude.springboot.chatreatbackend.app.services;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ConnectedUserDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.exceptions.ChatException;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.mappers.ConnectedUserMapper;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.models.ConnectedUser;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.springframework.stereotype.Service;

/**
 * Registro en memoria de los usuarios conectados, indexado por id de sesión WebSocket.
 */
@Service
public class ConnectedUserService {

    private final Map<String, ConnectedUser> usersBySession = new ConcurrentHashMap<>();
    private final ConnectedUserMapper mapper;

    public ConnectedUserService(ConnectedUserMapper mapper) {
        this.mapper = mapper;
    }

    /** Registra la sesión con ese nombre y la devuelve. Falla si otra sesión ya lo usa. */
    public synchronized ConnectedUserDto join(String sessionId, String username) {
        String name = username.strip();
        boolean taken = usersBySession.values().stream()
                .anyMatch(u -> u.username().equalsIgnoreCase(name) && !u.sessionId().equals(sessionId));
        if (taken) {
            throw new ChatException("El nombre '" + name + "' ya está en uso");
        }
        ConnectedUser user = new ConnectedUser(sessionId, name, Instant.now());
        usersBySession.put(sessionId, user);
        return mapper.toDto(user);
    }

    /** Quita la sesión. Devuelve el usuario que estaba registrado en ella, o vacío si no se había unido. */
    public Optional<ConnectedUserDto> leave(String sessionId) {
        return Optional.ofNullable(usersBySession.remove(sessionId)).map(mapper::toDto);
    }

    public List<ConnectedUserDto> list() {
        return usersBySession.values().stream()
                .sorted(Comparator.comparing(ConnectedUser::connectedAt))
                .map(mapper::toDto)
                .toList();
    }
}
