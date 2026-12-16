package com.harshitha.ledger.domain;

import jakarta.persistence.*;
import java.time.Instant;

@Entity
@Table(name = "dead_letters")
public class DeadLetter {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "original_topic", nullable = false)
    private String originalTopic;

    @Column(name = "message_key")
    private String messageKey;

    @Column(nullable = false, columnDefinition = "text")
    private String payload;

    @Column(name = "error_message", columnDefinition = "text")
    private String errorMessage;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "replayed_at")
    private Instant replayedAt;

    protected DeadLetter() {}

    public DeadLetter(String originalTopic, String messageKey, String payload, String errorMessage) {
        this.originalTopic = originalTopic;
        this.messageKey = messageKey;
        this.payload = payload;
        this.errorMessage = errorMessage;
    }

    public void markReplayed() { replayedAt = Instant.now(); }

    public Long getId() { return id; }
    public String getOriginalTopic() { return originalTopic; }
    public String getMessageKey() { return messageKey; }
    public String getPayload() { return payload; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getReplayedAt() { return replayedAt; }
}
