package com.smartpark.domain.feedback.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.feedback.entity.Feedback;
import com.smartpark.domain.feedback.service.FeedbackService;
import com.smartpark.domain.feedback.dto.FeedbackDto;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/feedbacks")
@RequiredArgsConstructor
public class FeedbackController {

    private final FeedbackService feedbackService;

    @GetMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<Page<FeedbackDto.Response>>> findAll(Pageable pageable) {
        return ResponseEntity.ok(ApiResponse.success(feedbackService.findAll(pageable).map(FeedbackDto.Response::from)));
    }

    @PostMapping
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<FeedbackDto.Response>> create(@Valid @RequestBody FeedbackDto.Request request) {
        return ResponseEntity.ok(ApiResponse.success(FeedbackDto.Response.from(feedbackService.create(request))));
    }

    @PutMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<FeedbackDto.Response>> updateOwn(@PathVariable Long id,
                                                                        @Valid @RequestBody FeedbackDto.Request request) {
        return ResponseEntity.ok(ApiResponse.success(FeedbackDto.Response.from(feedbackService.updateOwn(id, request))));
    }

    @DeleteMapping("/{id}")
    @org.springframework.security.access.prepost.PreAuthorize("hasRole('CUSTOMER')")
    public ResponseEntity<ApiResponse<String>> deleteOwn(@PathVariable Long id) {
        feedbackService.deleteOwn(id);
        return ResponseEntity.ok(ApiResponse.success("Feedback deleted"));
    }

    @PatchMapping("/{id}/status")
    @org.springframework.security.access.prepost.PreAuthorize("hasAnyRole('ADMIN', 'STAFF')")
    public ResponseEntity<ApiResponse<FeedbackDto.Response>> updateStatus(@PathVariable Long id, @RequestParam Feedback.FeedbackStatus status) {
        return ResponseEntity.ok(ApiResponse.success(FeedbackDto.Response.from(feedbackService.updateStatus(id, status))));
    }
}
