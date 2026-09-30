package com.smartpark.domain.chat.exception;

public class RetryableChatGeminiException extends ChatGeminiException {
    public RetryableChatGeminiException(String code, String message) { super(code, message); }
    public RetryableChatGeminiException(String code, String message, Throwable cause) { super(code, message, cause); }
    public RetryableChatGeminiException(String code, String message, String provider,
                                        String safeUserMessage, Throwable cause) {
        super(code, message, true, provider, safeUserMessage, cause);
    }
}
