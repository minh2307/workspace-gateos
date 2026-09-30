package com.smartpark.analytics.etl;

import com.fasterxml.jackson.databind.JsonNode;

import java.math.BigDecimal;

final class EventValue {
    private EventValue() {
    }

    static String text(JsonNode node, String fallback, String... names) {
        for (String name : names) {
            JsonNode value = node.path(name);
            if (!value.isMissingNode() && !value.isNull() && !value.asText().isBlank()) {
                return value.asText();
            }
        }
        return fallback;
    }

    static Long nullableLong(JsonNode node, String... names) {
        String value = text(node, null, names);
        if (value == null) return null;
        try {
            return Long.valueOf(value);
        } catch (NumberFormatException ignored) {
            return null;
        }
    }

    static BigDecimal decimal(JsonNode node, String... names) {
        String value = text(node, null, names);
        if (value == null) return BigDecimal.ZERO;
        try {
            return new BigDecimal(value);
        } catch (NumberFormatException ignored) {
            return BigDecimal.ZERO;
        }
    }
}
