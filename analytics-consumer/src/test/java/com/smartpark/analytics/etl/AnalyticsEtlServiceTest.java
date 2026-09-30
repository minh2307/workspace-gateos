package com.smartpark.analytics.etl;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.smartpark.analytics.config.AnalyticsKafkaConfiguration;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AnalyticsEtlServiceTest {
    private AnalyticsWarehouseRepository warehouse;
    private AnalyticsEtlService service;

    @BeforeEach
    void setUp() {
        warehouse = mock(AnalyticsWarehouseRepository.class);
        service = new AnalyticsEtlService(new ObjectMapper(), warehouse);
        when(warehouse.claim(anyString(), anyString(), anyString(), any())).thenReturn(true);
        when(warehouse.ensureDate(any())).thenReturn(20260715);
        when(warehouse.ensureTime(any())).thenReturn(2030);
        when(warehouse.park(any())).thenReturn(1L);
        when(warehouse.zone(any(), anyLong())).thenReturn(2L);
        when(warehouse.ticketType(any())).thenReturn(3L);
        when(warehouse.customerSegment(any())).thenReturn(4L);
        when(warehouse.paymentMethod(any())).thenReturn(5L);
        when(warehouse.attraction(any(), anyLong(), anyLong())).thenReturn(6L);
    }

    @Test
    void mapsPaymentToOrderAndPaymentFacts() {
        when(warehouse.insertPayment(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), any()))
                .thenReturn(2);

        EtlResult result = load(AnalyticsKafkaConfiguration.PAYMENT_SUCCESS);

        assertThat(result).isEqualTo(EtlResult.inserted(2));
        verify(warehouse).insertPayment(eq("event-1"), any(), eq(20260715), eq(2030),
                eq(1L), eq(4L), eq(5L), any(LocalDateTime.class));
    }

    @Test
    void mapsAllOperationalTopicsToTheirFacts() {
        when(warehouse.insertTicketSale(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), anyLong(), any())).thenReturn(1);
        when(warehouse.insertTicketUsage(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), anyLong(), anyLong(), any())).thenReturn(1);
        when(warehouse.insertIncident(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), any())).thenReturn(1);
        when(warehouse.insertMaintenance(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), any())).thenReturn(1);

        assertThat(load(AnalyticsKafkaConfiguration.TICKET_ISSUED).factRows()).isOne();
        assertThat(load(AnalyticsKafkaConfiguration.TICKET_USED).factRows()).isOne();
        assertThat(load(AnalyticsKafkaConfiguration.INCIDENT_CREATED).factRows()).isOne();
        assertThat(load(AnalyticsKafkaConfiguration.MAINTENANCE_CREATED).factRows()).isOne();

        verify(warehouse).insertTicketSale(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), anyLong(), any());
        verify(warehouse).insertTicketUsage(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), anyLong(), anyLong(), any());
        verify(warehouse).insertIncident(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), any());
        verify(warehouse).insertMaintenance(anyString(), any(), anyInt(), anyInt(), anyLong(), anyLong(), anyLong(), any());
    }

    @Test
    void duplicateEventIsANoOpBeforeDimensionLookup() {
        when(warehouse.claim(anyString(), anyString(), anyString(), any())).thenReturn(false);

        EtlResult result = load(AnalyticsKafkaConfiguration.TICKET_USED);

        assertThat(result).isEqualTo(EtlResult.duplicateEvent());
        verify(warehouse, never()).ensureDate(any());
        verify(warehouse, never()).insertTicketUsage(anyString(), any(), anyInt(), anyInt(), anyLong(),
                anyLong(), anyLong(), anyLong(), anyLong(), any());
    }

    @Test
    void invalidJsonIsRejectedBeforeClaimingEvent() {
        assertThatThrownBy(() -> service.load("event-1", "payment.success",
                AnalyticsKafkaConfiguration.PAYMENT_SUCCESS, "not-json", 0L))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Invalid analytics event JSON");

        verify(warehouse, never()).claim(anyString(), anyString(), anyString(), any());
    }

    private EtlResult load(String topic) {
        return service.load("event-1", topic, topic,
                "{\"occurredAt\":\"2026-07-15T20:30:00+07:00\"}", 0L);
    }
}
