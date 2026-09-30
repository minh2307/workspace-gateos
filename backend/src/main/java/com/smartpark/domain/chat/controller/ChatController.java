package com.smartpark.domain.chat.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.chat.dto.ChatDto;
import com.smartpark.domain.chat.service.ChatService;
import com.smartpark.domain.chat.service.ChatStreamingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController @RequestMapping("/api/v1/chat") @RequiredArgsConstructor
@PreAuthorize("hasAnyRole('CUSTOMER','ADMIN')")
public class ChatController {
    private final ChatService service;
    private final ChatStreamingService streaming;

    @PostMapping
    public ResponseEntity<ApiResponse<ChatDto.Response>> chat(@Valid @RequestBody ChatDto.Request request) {
        return ResponseEntity.ok(ApiResponse.success(service.chat(request)));
    }
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatDto.Request request) {
        return streaming.stream(request);
    }
    @GetMapping("/history")
    public ResponseEntity<ApiResponse<ChatDto.History>> history() {
        return ResponseEntity.ok(ApiResponse.success(service.history()));
    }
    @DeleteMapping("/history")
    public ResponseEntity<ApiResponse<Long>> deleteHistory() {
        return ResponseEntity.ok(ApiResponse.success("Chat history deleted", service.deleteHistory()));
    }
}
