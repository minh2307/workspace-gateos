package com.smartpark.domain.forecast.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.domain.auth.entity.User;
import com.smartpark.domain.forecast.config.ForecastProperties;
import com.smartpark.domain.forecast.dto.ForecastDto.CreateRequest;
import com.smartpark.domain.forecast.entity.ForecastRequestEntity;
import com.smartpark.domain.forecast.model.ForecastEnums.*;
import com.smartpark.domain.forecast.repository.*;
import com.smartpark.security.CurrentUserService;
import io.micrometer.core.instrument.simple.SimpleMeterRegistry;
import org.junit.jupiter.api.Test;

import java.time.*;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class ForecastRequestServiceTest {
    @Test
    void duplicateRequestReturnsCachedRecordWithoutNewGeminiWork() {
        ForecastRequestRepository requests = mock(ForecastRequestRepository.class);
        ForecastResultRepository results = mock(ForecastResultRepository.class);
        ForecastFeatureBuilder builder = mock(ForecastFeatureBuilder.class);
        CurrentUserService users = mock(CurrentUserService.class);
        ForecastAuditService audit = mock(ForecastAuditService.class);
        ForecastProperties props = new ForecastProperties();
        User user = User.builder().id(7L).build();
        CreateRequest input = new CreateRequest(1L, ForecastType.VISITOR_DAILY, LocalDate.of(2026, 7, 20), LocalDate.of(2026, 7, 26), 90);
        ForecastRequestEntity cached = ForecastRequestEntity.builder().id(3L).forecastCode("FC-CACHED")
                .forecastType(input.forecastType()).parkId(1L).forecastFrom(input.forecastFrom()).forecastTo(input.forecastTo())
                .historyDays(90).status(RequestStatus.COMPLETED).requestedBy(user).requestedAt(LocalDateTime.now()).build();
        when(builder.parkExists(1L)).thenReturn(true);
        when(users.currentUser()).thenReturn(user);
        when(requests.findFirstByInputHashAndRequestedAtAfterAndStatusInOrderByRequestedAtDesc(anyString(), any(), anyCollection()))
                .thenReturn(Optional.of(cached));
        when(results.findByRequestIdOrderByForecastDate(3L)).thenReturn(List.of());
        ForecastRequestService service = new ForecastRequestService(requests, results, builder, users, props, audit,
                new ObjectMapper(), new SimpleMeterRegistry());
        assertEquals("FC-CACHED", service.create(input).forecastCode());
        verify(requests, never()).save(any());
        verifyNoInteractions(audit);
    }
}
