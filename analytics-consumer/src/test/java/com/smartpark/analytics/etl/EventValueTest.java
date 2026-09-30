package com.smartpark.analytics.etl;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.Test;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;

class EventValueTest {
    private final ObjectMapper mapper = new ObjectMapper();

    @Test
    void readsAliasesAndUsesSafeFallbacks() throws Exception {
        var payload = mapper.readTree("{\"parkId\":\"P1\",\"amount\":\"1250.50\",\"customerId\":42}");

        assertThat(EventValue.text(payload, "UNKNOWN", "missing", "parkId")).isEqualTo("P1");
        assertThat(EventValue.decimal(payload, "amount")).isEqualByComparingTo(new BigDecimal("1250.50"));
        assertThat(EventValue.nullableLong(payload, "customerId")).isEqualTo(42L);
        assertThat(EventValue.decimal(payload, "bad")).isZero();
        assertThat(EventValue.nullableLong(payload, "bad")).isNull();
    }
}
