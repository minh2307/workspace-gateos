package com.smartpark.common.response;

import com.fasterxml.jackson.annotation.JsonInclude;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@JsonInclude(JsonInclude.Include.NON_NULL)
public class ApiResponse<T> {

    private int status;
    private String message;
    private String errorCode;
    private Boolean retryable;
    private String provider;
    private T data;

    public boolean isSuccess() {
        return status >= 200 && status < 300;
    }

    public static <T> ApiResponse<T> success(T data) {
        return ApiResponse.<T>builder()
                .status(200)
                .message("Success")
                .data(data)
                .build();
    }

    public static <T> ApiResponse<T> success(String message, T data) {
        return ApiResponse.<T>builder()
                .status(200)
                .message(message)
                .data(data)
                .build();
    }

    public static <T> ApiResponse<T> created(T data) {
        return ApiResponse.<T>builder()
                .status(201)
                .message("Created")
                .data(data)
                .build();
    }

    public static ApiResponse<Void> error(int status, String message) {
        return ApiResponse.<Void>builder()
                .status(status)
                .message(message)
                .build();
    }

    public static ApiResponse<Void> error(int status, String errorCode, String message) {
        return ApiResponse.<Void>builder()
                .status(status)
                .errorCode(errorCode)
                .message(message)
                .build();
    }

    public static ApiResponse<Void> aiError(int status, String errorCode, String message,
                                            boolean retryable, String provider) {
        return ApiResponse.<Void>builder()
                .status(status)
                .errorCode(errorCode)
                .message(message)
                .retryable(retryable)
                .provider(provider)
                .build();
    }
}
