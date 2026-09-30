package com.smartpark.domain.chat.service;

import com.smartpark.domain.chat.model.ChatContext;
import com.smartpark.domain.chat.model.KnowledgeSnippet;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class CustomerAnswerServiceTest {
    private final CustomerAnswerService service = new CustomerAnswerService();

    @Test void returnsHoursFromVerifiedBusinessFactsWithoutModel() {
        ChatContext context = new ChatContext(Map.of("knowledge", List.of(), "parks", List.of(Map.of(
                "name", "SmartPark Central", "openTime", "08:00", "closeTime", "21:00"))),
                List.of("BUSINESS:PARKS"));
        var result = service.answer("SmartPark mở cửa lúc mấy giờ?", context).orElseThrow();
        assertTrue(result.answer().contains("08:00"));
        assertEquals("deterministic", result.provider());
        assertTrue(result.grounded());
    }

    @Test void returnsTicketTypesFromDatabaseFacts() {
        ChatContext context = new ChatContext(Map.of("knowledge", List.of(), "ticketTypes", List.of(Map.of(
                "name", "Vé người lớn", "standardPrice", new BigDecimal("250000")))),
                List.of("BUSINESS:TICKET_TYPES"));
        var result = service.answer("Có những loại vé nào?", context).orElseThrow();
        assertTrue(result.answer().contains("Vé người lớn"));
        assertTrue(result.answer().contains("250.000"));
    }

    @Test void returnsSafeAnswerImmediatelyWhenRetrievalIsEmpty() {
        ChatContext context = new ChatContext(Map.of("knowledge", List.of()), List.of());
        var result = service.answer("Thông tin không tồn tại xyz?", context).orElseThrow();
        assertEquals(CustomerAnswerService.NO_CONTEXT, result.answer());
        assertFalse(result.grounded());
    }

    @Test void ignoresMisleadingRetrievalForQuestionOutsideSmartParkDomain() {
        KnowledgeSnippet misleading = new KnowledgeSnippet("FAQ:parking", "Bãi giữ xe máy",
                "SmartPark có khu vực gửi xe dành cho khách tham quan.", 10);
        ChatContext context = new ChatContext(Map.of("knowledge", List.of(misleading)),
                List.of(misleading.sourceId()));

        var result = service.answer("Có dịch vụ sửa xe máy không?", context).orElseThrow();

        assertEquals(CustomerAnswerService.NO_CONTEXT, result.answer());
        assertFalse(result.grounded());
        assertTrue(result.citations().isEmpty());
        assertEquals("deterministic", result.provider());
    }

    @Test void usesRefundKnowledgeCitation() {
        KnowledgeSnippet refund = new KnowledgeSnippet("ARTICLE:refund-policy", "Quy định hoàn vé",
                "Yêu cầu hoàn vé được bộ phận hỗ trợ xem xét theo chính sách.", 10);
        ChatContext context = new ChatContext(Map.of("knowledge", List.of(refund)), List.of(refund.sourceId()));
        var result = service.answer("Quy định hoàn vé là gì?", context).orElseThrow();
        assertEquals(List.of("ARTICLE:refund-policy"), result.citations());
        assertTrue(result.answer().contains("hoàn vé"));
    }
}
