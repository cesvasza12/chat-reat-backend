package com.cesvasza.chat.claude.springboot.chatreatbackend.app.mappers;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ConnectedUserDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.models.ConnectedUser;
import org.springframework.stereotype.Component;

@Component
public class ConnectedUserMapper {

    public ConnectedUserDto toDto(ConnectedUser user) {
        return new ConnectedUserDto(user.username(), user.connectedAt());
    }
}
