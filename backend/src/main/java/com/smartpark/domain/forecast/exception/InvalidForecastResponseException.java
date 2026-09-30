package com.smartpark.domain.forecast.exception;

public class InvalidForecastResponseException extends RuntimeException {
    public InvalidForecastResponseException(String message) { super(message); }
    public InvalidForecastResponseException(String message, Throwable cause) { super(message, cause); }
}
