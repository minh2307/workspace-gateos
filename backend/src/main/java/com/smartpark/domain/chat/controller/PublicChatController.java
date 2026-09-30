package com.smartpark.domain.chat.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.chat.dto.ChatDto;
import com.smartpark.domain.chat.service.ChatService;
import com.smartpark.domain.chat.service.ChatStreamingService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.http.MediaType;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

/** Guest endpoint deliberately has no history or account-specific context. */
@RestController
@RequestMapping("/api/v1/public/chat")
@RequiredArgsConstructor
public class PublicChatController {
    private final ChatService service;
    private final ChatStreamingService streaming;
    @PostMapping
    public ResponseEntity<ApiResponse<ChatDto.Response>> chat(@Valid @RequestBody ChatDto.PublicRequest request) {
        return ResponseEntity.ok(ApiResponse.success(service.publicChat(request)));
    }
    @PostMapping(value = "/stream", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    public SseEmitter stream(@Valid @RequestBody ChatDto.PublicRequest request) {
        return streaming.streamPublic(request);
    }
}
