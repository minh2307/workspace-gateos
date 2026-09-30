package com.smartpark.domain.forecast.exception;

import lombok.Getter;

@Getter
public class InsufficientDataException extends RuntimeException {
    private final int available;
    private final int required;

    public InsufficientDataException(int available, int required) {
        super("Insufficient analytics history: " + available + " qualifying days available, " + required + " required");
        this.available = available;
        this.required = required;
    }
}
