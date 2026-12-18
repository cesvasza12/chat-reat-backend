package com.cesvasza.chat.claude.springboot.chatreatbackend.app.controllers;

import static org.assertj.core.api.Assertions.assertThat;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatEventDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ChatMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ConnectedUserDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.ErrorMessageDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.JoinRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.SendMessageRequest;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.TypingDto;
import com.cesvasza.chat.claude.springboot.chatreatbackend.app.dtos.TypingRequest;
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
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

@ActiveProfiles("test")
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
    void joiningAndLeavingIsAnnouncedToEveryone() throws Exception {
        StompSession observer = connect();
        StompSession pedro = connect();
        BlockingQueue<ChatEventDto> events = subscribe(observer, "/topic/events", ChatEventDto.class);
        BlockingQueue<ConnectedUserDto> pedroJoined = subscribe(pedro, "/user/queue/joined", ConnectedUserDto.class);

        pedro.send("/app/chat.join", new JoinRequest("Pedro"));
        ChatEventDto joined = events.poll(5, TimeUnit.SECONDS);
        assertThat(joined).isNotNull();
        assertThat(joined.type()).isEqualTo(ChatEventDto.Type.JOINED);
        assertThat(joined.username()).isEqualTo("Pedro");
        assertThat(joined.message()).isEqualTo("Pedro se ha conectado al chat");
        assertThat(joined.occurredAt()).isNotNull();
        assertThat(pedroJoined.poll(5, TimeUnit.SECONDS)).isNotNull();

        // Un join repetido de la misma sesión no se vuelve a anunciar.
        pedro.send("/app/chat.join", new JoinRequest("Pedro"));
        assertThat(pedroJoined.poll(5, TimeUnit.SECONDS)).isNotNull();

        pedro.disconnect();
        ChatEventDto left = events.poll(5, TimeUnit.SECONDS);
        assertThat(left).isNotNull();
        assertThat(left.type()).isEqualTo(ChatEventDto.Type.LEFT);
        assertThat(left.message()).isEqualTo("Pedro ha salido del chat");
        assertThat(events).isEmpty();

        observer.disconnect();
    }

    @Test
    void typingStateIsBroadcastWithTheSessionUsername() throws Exception {
        StompSession ana = connect();
        StompSession pedro = connect();
        BlockingQueue<TypingDto> anaTyping = subscribe(ana, "/topic/typing", TypingDto.class);
        BlockingQueue<ConnectedUserDto> pedroJoined = subscribe(pedro, "/user/queue/joined", ConnectedUserDto.class);

        pedro.send("/app/chat.join", new JoinRequest("Pedro"));
        assertThat(pedroJoined.poll(5, TimeUnit.SECONDS)).isNotNull();

        pedro.send("/app/chat.typing", new TypingRequest(true));
        assertThat(anaTyping.poll(5, TimeUnit.SECONDS)).isEqualTo(new TypingDto("Pedro", true));

        pedro.send("/app/chat.typing", new TypingRequest(false));
        assertThat(anaTyping.poll(5, TimeUnit.SECONDS)).isEqualTo(new TypingDto("Pedro", false));

        ana.disconnect();
        pedro.disconnect();
    }

    @Test
    void typingWithoutJoiningReturnsPrivateErrorAndIsNotBroadcast() throws Exception {
        StompSession anonymous = connect();
        BlockingQueue<ErrorMessageDto> errors = subscribe(anonymous, "/user/queue/errors", ErrorMessageDto.class);
        BlockingQueue<TypingDto> typing = subscribe(anonymous, "/topic/typing", TypingDto.class);

        anonymous.send("/app/chat.typing", new TypingRequest(true));

        assertThat(errors.poll(5, TimeUnit.SECONDS)).extracting(ErrorMessageDto::error).asString().contains("unirte");
        assertThat(typing).isEmpty();
        anonymous.disconnect();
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
