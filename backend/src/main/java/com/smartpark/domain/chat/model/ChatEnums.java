package com.smartpark.domain.chat.model;

public final class ChatEnums {
    private ChatEnums() {}

    public enum ChatMode { CUSTOMER, ADMIN, KNOWLEDGE, ANALYTICS, FORECAST }
    public enum MessageRole { USER, ASSISTANT }
    public enum RecordStatus { ACTIVE, INACTIVE }
    public enum SessionStatus { ACTIVE, CLOSED }
    public enum Audience { ALL, CUSTOMER, ADMIN }
}
