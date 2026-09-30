package com.smartpark.domain.chat.exception;

import lombok.Getter;

@Getter
public class ChatGeminiException extends RuntimeException {
    private final String errorCode;
    private final boolean retryable;
    private final String provider;
    private final String safeUserMessage;

    public ChatGeminiException(String errorCode, String message) {
        this(errorCode, message, false, null, null, null);
    }
    public ChatGeminiException(String errorCode, String message, Throwable cause) {
        this(errorCode, message, false, null, null, cause);
    }
    public ChatGeminiException(String errorCode, String message, boolean retryable, String provider,
                               String safeUserMessage, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.retryable = retryable;
        this.provider = provider;
        this.safeUserMessage = safeUserMessage;
    }
}
