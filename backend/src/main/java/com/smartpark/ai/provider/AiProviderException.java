package com.smartpark.ai.provider;

import lombok.Getter;

@Getter
public class AiProviderException extends RuntimeException {
    private final String code;
    private final boolean retryable;
    private final String provider;
    private final String safeUserMessage;

    public AiProviderException(String code, String message, boolean retryable) {
        this(code, message, retryable, null, null, null);
    }
    public AiProviderException(String code, String message, boolean retryable, Throwable cause) {
        this(code, message, retryable, null, null, cause);
    }
    public AiProviderException(String code, String message, boolean retryable, String provider,
                               String safeUserMessage, Throwable cause) {
        super(message, cause);
        this.code = code;
        this.retryable = retryable;
        this.provider = provider;
        this.safeUserMessage = safeUserMessage;
    }
}
