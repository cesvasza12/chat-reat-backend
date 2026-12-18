package com.cesvasza.chat.claude.springboot.chatreatbackend.app.models;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import java.time.Instant;

/**
 * Mensaje de chat persistido en PostgreSQL (Supabase); la tabla la crea Flyway. La hora ({@code sentAt}) la asigna el servidor al recibirlo.
 */
@Entity
@Table(name = "chat_messages")
public class ChatMessage {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 30)
    private String username;

    @Column(nullable = false, length = 1000)
    private String content;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    protected ChatMessage() {
        // required by JPA
    }

    public ChatMessage(String username, String content, Instant sentAt) {
        this.username = username;
        this.content = content;
        this.sentAt = sentAt;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getContent() { return content; }
    public Instant getSentAt() { return sentAt; }
}
