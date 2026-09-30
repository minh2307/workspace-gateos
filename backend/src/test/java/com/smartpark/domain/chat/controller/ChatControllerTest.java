package com.smartpark.domain.chat.controller;

import com.smartpark.domain.chat.dto.ChatDto;
import com.smartpark.domain.chat.model.ChatEnums.ChatMode;
import com.smartpark.domain.chat.service.ChatService;
import com.smartpark.domain.chat.service.ChatStreamingService;
import com.smartpark.common.exception.AiServiceException;
import com.smartpark.security.*;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.*;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import java.time.LocalDateTime;
import java.util.List;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(ChatController.class) @AutoConfigureMockMvc(addFilters = false)
@Import(ChatControllerTest.MethodSecurityConfig.class) @ActiveProfiles("test")
class ChatControllerTest {
    @EnableMethodSecurity static class MethodSecurityConfig {}
    @Autowired MockMvc mvc;
    @MockBean ChatService service;
    @MockBean ChatStreamingService streamingService;
    @MockBean JwtService jwtService; @MockBean JwtAuthenticationFilter jwtAuthenticationFilter; @MockBean RateLimitFilter rateLimitFilter;

    @Test @WithMockUser(roles = "CUSTOMER") void customerCanChatAndManageOwnHistory() throws Exception {
        when(service.chat(any())).thenReturn(new ChatDto.Response("CHAT-1", ChatMode.CUSTOMER, "Thông tin đã xác minh",
                true, false, "gemini-test", List.of("ARTICLE:visit-rules"), 10, 5, LocalDateTime.now(), "AVAILABLE"));
        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"CUSTOMER\",\"question\":\"Giờ mở cửa?\"}"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.sessionCode").value("CHAT-1"));
        when(service.history()).thenReturn(new ChatDto.History(List.of()));
        mvc.perform(get("/api/v1/chat/history")).andExpect(status().isOk());
        mvc.perform(delete("/api/v1/chat/history")).andExpect(status().isOk());
    }
    @Test @WithMockUser(roles = "EMPLOYEE") void employeeCannotUseChatApi() throws Exception {
        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"CUSTOMER\",\"question\":\"hello\"}"))
                .andExpect(status().isForbidden());
    }

    @Test @WithMockUser(roles = "CUSTOMER") void providerFailureUsesSafeStructuredEnvelope() throws Exception {
        when(service.chat(any())).thenThrow(new AiServiceException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                "OLLAMA_UNAVAILABLE", "Trợ lý AI cục bộ đang tạm thời không khả dụng. Vui lòng thử lại sau.",
                true, "spring-ai-ollama"));

        mvc.perform(post("/api/v1/chat").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"mode\":\"CUSTOMER\",\"question\":\"Giờ mở cửa?\"}"))
                .andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.success").value(false))
                .andExpect(jsonPath("$.errorCode").value("OLLAMA_UNAVAILABLE"))
                .andExpect(jsonPath("$.retryable").value(true))
                .andExpect(jsonPath("$.provider").value("spring-ai-ollama"))
                .andExpect(jsonPath("$.message").value("Trợ lý AI cục bộ đang tạm thời không khả dụng. Vui lòng thử lại sau."));
    }
}
