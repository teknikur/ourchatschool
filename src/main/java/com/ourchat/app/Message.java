package com.ourchat.app;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.UUID;

public class Message {
    private static DateTimeFormatter TIME_FORMAT = DateTimeFormatter.ofPattern("HH:mm:ss");
    private final String messageId, senderId, recipientId, content;
    private final LocalDateTime timestamp;

    // Constructor 1: Outgoing messages (generates ID and timestamp automatically)
    public Message(String senderId, String recipientId, String content) {
        this(UUID.randomUUID().toString(), senderId, recipientId, content, LocalDateTime.now());
    }

    // Constructor 2: Incoming/reconstructed messages (validates and assigns all 5 final fields)
    public Message(String messageId, String senderId, String recipientId, String content, LocalDateTime timestamp) {
        this.messageId = Objects.requireNonNull(messageId, "messageId cannot be null");
        this.senderId = Objects.requireNonNull(senderId, "senderId cannot be null");
        this.recipientId = Objects.requireNonNull(recipientId, "recipientId cannot be null");
        this.content = Objects.requireNonNull(content, "content cannot be null");
        this.timestamp = Objects.requireNonNull(timestamp, "timestamp cannot be null");
    }

    // TODO: Write your 5 public getters (getMessageId, getSenderId, getRecipientId, getContent, getTimestamp)
    // TODO: Override public String toString()
    public String getMessageId() {

        return messageId;

    }

    public String getSenderId() {

        return senderId;

    }

    public String getRecipientId() {
        return recipientId;
    }

    public String getContent() {
        return content;
    }

    public LocalDateTime getTimeStamp(){
        return timestamp;
    }
    
    @Override
    public String toString() {
        return "[" + timestamp.format(TIME_FORMAT) + "] " + senderId + "->" + recipientId + ": " + content;
    }
}
