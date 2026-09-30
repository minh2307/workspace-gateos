package com.smartpark.domain.bi.controller;

import com.smartpark.domain.bi.dto.AnalyticsDto.AnalyticsFilter;
import com.smartpark.domain.bi.dto.AnalyticsDto.OverviewResponse;
import com.smartpark.domain.bi.service.AdminAnalyticsService;
import com.smartpark.security.JwtAuthenticationFilter;
import com.smartpark.security.JwtService;
import com.smartpark.security.RateLimitFilter;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.context.annotation.Import;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

import java.math.BigDecimal;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(AdminAnalyticsController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(AdminAnalyticsControllerTest.MethodSecurityConfig.class)
@ActiveProfiles("test")
class AdminAnalyticsControllerTest {
    @EnableMethodSecurity static class MethodSecurityConfig { }

    @Autowired MockMvc mvc;
    @MockBean AdminAnalyticsService analytics;
    @MockBean JwtService jwtService;
    @MockBean JwtAuthenticationFilter jwtAuthenticationFilter;
    @MockBean RateLimitFilter rateLimitFilter;

    @Test
    @WithMockUser(roles = "ADMIN")
    void adminGetsDashboardSummaryAndDateRangeIsForwarded() throws Exception {
        when(analytics.overview(any())).thenReturn(OverviewResponse.builder()
                .todayRevenue(BigDecimal.TEN).monthRevenue(BigDecimal.valueOf(100))
                .totalRevenue(BigDecimal.valueOf(90)).totalOrders(7).ticketsSold(12)
                .periodFrom(LocalDate.of(2026, 7, 1)).periodTo(LocalDate.of(2026, 7, 19)).build());

        mvc.perform(get("/api/v1/admin/analytics/overview")
                        .param("from", "2026-07-01").param("to", "2026-07-19").param("parkId", "DEV-PARK-001"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.todayRevenue").value(10))
                .andExpect(jsonPath("$.data.totalOrders").value(7));

        ArgumentCaptor<AnalyticsFilter> filter = ArgumentCaptor.forClass(AnalyticsFilter.class);
        verify(analytics).overview(filter.capture());
        assertEquals(LocalDate.of(2026, 7, 1), filter.getValue().getFrom());
        assertEquals(LocalDate.of(2026, 7, 19), filter.getValue().getTo());
        assertEquals("DEV-PARK-001", filter.getValue().getParkId());
    }

    @Test
    @WithMockUser(roles = "CUSTOMER")
    void customerIsForbidden() throws Exception {
        mvc.perform(get("/api/v1/admin/analytics/overview")).andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(roles = "EMPLOYEE")
    void employeeIsForbidden() throws Exception {
        mvc.perform(get("/api/v1/admin/analytics/overview")).andExpect(status().isForbidden());
    }
}
