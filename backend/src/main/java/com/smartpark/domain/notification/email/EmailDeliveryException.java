package com.smartpark.domain.notification.email;

import lombok.Getter;

@Getter
public class EmailDeliveryException extends RuntimeException {
    private final String errorCode;
    private final boolean retryable;

    public EmailDeliveryException(String errorCode, boolean retryable, String message, Throwable cause) {
        super(message, cause);
        this.errorCode = errorCode;
        this.retryable = retryable;
    }
}
