package com.cesvasza.chat.claude.springboot.chatreatbackend.app.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ConnectedUserDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ErrorMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.JoinRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.SendMessageRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.repositories.ChatMessageRepository;
import java.lang.reflect.Type;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ChatWebSocketIntegrationTest {

    @LocalServerPort
    private int port;

    @Autowired
    private ChatMessageRepository repository;

    private WebSocketStompClient stompClient;

    @BeforeEach
    void setUp() {
        stompClient = new WebSocketStompClient(new StandardWebSocketClient());
        stompClient.setMessageConverter(new JacksonJsonMessageConverter());
    }

    @AfterEach
    void tearDown() {
        stompClient.stop();
    }

    @Test
    void messageFromOneUserIsDeliveredToOthersAndStored() throws Exception {
        StompSession ana = connect();
        StompSession beto = connect();

        BlockingQueue<ConnectedUserDto[]> betoUsers = subscribe(beto, "/topic/users", ConnectedUserDto[].class);
        BlockingQueue<ChatMessageDto> betoMessages = subscribe(beto, "/topic/messages", ChatMessageDto.class);
        BlockingQueue<ConnectedUserDto> betoJoined = subscribe(beto, "/user/queue/joined", ConnectedUserDto.class);

        beto.send("/app/chat.join", new JoinRequest("beto"));
        assertThat(betoJoined.poll(5, TimeUnit.SECONDS)).extracting(ConnectedUserDto::username).isEqualTo("beto");
        assertThat(betoUsers.poll(5, TimeUnit.SECONDS)).extracting(ConnectedUserDto::username).containsExactly("beto");

        ana.send("/app/chat.join", new JoinRequest("ana"));
        assertThat(betoUsers.poll(5, TimeUnit.SECONDS)).extracting(ConnectedUserDto::username)
                .containsExactlyInAnyOrder("beto", "ana");

        ana.send("/app/chat.send", new SendMessageRequest("hola beto"));
        ChatMessageDto received = betoMessages.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.username()).isEqualTo("ana");
        assertThat(received.content()).isEqualTo("hola beto");
        assertThat(received.sentAt()).isNotNull();
        assertThat(repository.findById(received.id())).isPresent();

        ana.disconnect();
        assertThat(betoUsers.poll(5, TimeUnit.SECONDS)).extracting(ConnectedUserDto::username).containsExactly("beto");
        beto.disconnect();
    }

    @Test
    void sendingWithoutJoiningReturnsPrivateError() throws Exception {
        StompSession anonymous = connect();
        BlockingQueue<ErrorMessageDto> errors = subscribe(anonymous, "/user/queue/errors", ErrorMessageDto.class);

        anonymous.send("/app/chat.send", new SendMessageRequest("hola"));

        ErrorMessageDto error = errors.poll(5, TimeUnit.SECONDS);
        assertThat(error).isNotNull();
        assertThat(error.error()).contains("unirte");
        anonymous.disconnect();
    }

    @Test
    void joiningWithANameInUseReturnsPrivateError() throws Exception {
        StompSession first = connect();
        StompSession second = connect();
        BlockingQueue<ConnectedUserDto> firstJoined = subscribe(first, "/user/queue/joined", ConnectedUserDto.class);
        BlockingQueue<ConnectedUserDto> secondJoined = subscribe(second, "/user/queue/joined", ConnectedUserDto.class);
        BlockingQueue<ErrorMessageDto> secondErrors = subscribe(second, "/user/queue/errors", ErrorMessageDto.class);

        first.send("/app/chat.join", new JoinRequest("carla"));
        assertThat(firstJoined.poll(5, TimeUnit.SECONDS)).isNotNull();

        second.send("/app/chat.join", new JoinRequest("Carla"));
        ErrorMessageDto error = secondErrors.poll(5, TimeUnit.SECONDS);
        assertThat(error).isNotNull();
        assertThat(error.error()).contains("ya está en uso");
        assertThat(secondJoined).isEmpty();

        first.disconnect();
        second.disconnect();
    }

    private StompSession connect() throws Exception {
        return stompClient.connectAsync("ws://localhost:" + port + "/ws", new StompSessionHandlerAdapter() { })
                .get(5, TimeUnit.SECONDS);
    }

    private static <T> BlockingQueue<T> subscribe(StompSession session, String destination, Type type) {
        BlockingQueue<T> queue = new LinkedBlockingQueue<>();
        session.subscribe(destination, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return type;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders headers, Object payload) {
                queue.add((T) payload);
            }
        });
        return queue;
    }
}
