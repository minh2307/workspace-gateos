package com.smartpark.common.exception;

import lombok.Getter;
import org.springframework.http.HttpStatus;

/** Safe, structured AI failure exposed by the API envelope. */
@Getter
public class AiServiceException extends BusinessException {
    private final boolean retryable;
    private final String provider;

    public AiServiceException(HttpStatus status, String errorCode, String safeMessage,
                              boolean retryable, String provider) {
        super(status, errorCode, safeMessage);
        this.retryable = retryable;
        this.provider = provider;
    }
}
