package com.smartpark.domain.forecast.exception;

public class RetryableGeminiException extends GeminiClientException {
    public RetryableGeminiException(String code, String message) { super(code, message, true); }
    public RetryableGeminiException(String code, String message, Throwable cause) { super(code, message, true, cause); }
}
