package com.smartpark.domain.forecast.exception;

public class GeminiClientException extends RuntimeException {
    private final boolean retryable;
    private final String errorCode;

    public GeminiClientException(String errorCode, String message, boolean retryable) {
        super(message);
        this.errorCode = errorCode;
        this.retryable = retryable;
    }
    public GeminiClientException(String errorCode, String message, boolean retryable, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.retryable = retryable;
    }
    public boolean isRetryable() { return retryable; }
    public String getErrorCode() { return errorCode; }
}
