package com.smartpark.domain.chat.controller;

import com.smartpark.common.response.ApiResponse;
import com.smartpark.domain.chat.service.AiDiagnosticsService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

@RestController
@RequestMapping("/api/v1/admin/ai")
@RequiredArgsConstructor
@PreAuthorize("hasRole('ADMIN')")
public class AiDiagnosticsController {
    private final AiDiagnosticsService diagnostics;

    @GetMapping("/diagnostics")
    public ApiResponse<Map<String, Object>> diagnostics() {
        return ApiResponse.success(diagnostics.diagnostics());
    }
}
