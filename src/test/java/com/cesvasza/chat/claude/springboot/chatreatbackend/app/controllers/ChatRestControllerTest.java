package com.cesvasza.chat.claude.springboot.chatreatbackend.app.controllers;

import static org.hamcrest.Matchers.contains;
import static org.hamcrest.Matchers.everyItem;
import static org.hamcrest.Matchers.instanceOf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.cesvasza.chat.claude.springboot.chatreatbackend.app.services.ChatMessageService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.web.servlet.MockMvc;

@ActiveProfiles("test")
@SpringBootTest
@AutoConfigureMockMvc
class ChatRestControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ChatMessageService messageService;

    @Test
    void messagesReturnsHistoryInChronologicalOrder() throws Exception {
        messageService.save("ana", "primero");
        messageService.save("beto", "segundo");

        mockMvc.perform(get("/api/messages"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[-2:].content", contains("primero", "segundo")))
                .andExpect(jsonPath("$[-2:].username", contains("ana", "beto")))
                .andExpect(jsonPath("$[-2:].sentAt", everyItem(instanceOf(String.class))));
    }

    @Test
    void usersReturnsJsonArray() throws Exception {
        mockMvc.perform(get("/api/users"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray());
    }

    @Test
    void allowsConfiguredFrontendOrigin() throws Exception {
        mockMvc.perform(get("/api/messages").header("Origin", "http://localhost:5173"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }
}
