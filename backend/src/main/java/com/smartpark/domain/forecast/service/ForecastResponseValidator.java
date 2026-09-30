package com.smartpark.domain.forecast.service;

import com.fasterxml.jackson.databind.*;
import com.smartpark.domain.forecast.entity.ForecastRequestEntity;
import com.smartpark.domain.forecast.exception.InvalidForecastResponseException;
import com.smartpark.domain.forecast.model.GeminiForecastOutput;
import com.smartpark.domain.forecast.model.GeminiForecastOutput.Prediction;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.*;
import java.util.regex.Pattern;

@Component
public class ForecastResponseValidator {
    private static final Pattern PEAK = Pattern.compile("(?:[01]\\d|2[0-3]):[0-5]\\d-(?:[01]\\d|2[0-3]):[0-5]\\d");
    private static final Pattern HTML = Pattern.compile("<[^>]*>|(?i)javascript:|(?i)onerror\\s*=");
    private final ObjectMapper strictMapper;

    public ForecastResponseValidator(ObjectMapper mapper) {
        strictMapper = mapper.copy().enable(DeserializationFeature.FAIL_ON_UNKNOWN_PROPERTIES);
    }

    public GeminiForecastOutput validate(String json, ForecastRequestEntity request) {
        final GeminiForecastOutput raw;
        try { raw = strictMapper.readValue(json, GeminiForecastOutput.class); }
        catch (Exception ex) { throw new InvalidForecastResponseException("Gemini output is not valid forecast JSON", ex); }
        if (raw == null || raw.forecastType() != request.getForecastType() || !Objects.equals(raw.parkId(), request.getParkId())) {
            throw invalid("forecastType or parkId mismatch");
        }
        Set<LocalDate> expectedDates = new LinkedHashSet<>();
        request.getForecastFrom().datesUntil(request.getForecastTo().plusDays(1)).forEach(expectedDates::add);
        if (raw.predictions() == null) throw invalid("predictions missing");
        Set<LocalDate> actual = new HashSet<>();
        for (Prediction p : raw.predictions()) {
            if (p == null || p.date() == null || !actual.add(p.date())) throw invalid("duplicate or missing forecast date");
            if (!expectedDates.contains(p.date())) throw invalid("forecast date outside request range");
            validateNumbers(p);
            if (p.peakHours() == null || p.peakHours().stream().anyMatch(v -> v == null || !PEAK.matcher(v).matches()))
                throw invalid("peakHours has invalid format");
            if (!Set.of("LOW", "MEDIUM", "HIGH").contains(p.riskLevel())) throw invalid("invalid riskLevel");
        }
        if (!actual.equals(expectedDates)) throw invalid("forecast does not cover every requested date");
        String summary = sanitize(raw.summary(), 1000);
        List<String> recommendations = raw.recommendations() == null ? List.of() : raw.recommendations().stream()
                .limit(10).map(v -> sanitize(v, 300)).toList();
        return new GeminiForecastOutput(raw.forecastType(), raw.parkId(), List.copyOf(raw.predictions()), summary, recommendations);
    }

    private void validateNumbers(Prediction p) {
        if (p.expectedValue() == null || p.lowerBound() == null || p.upperBound() == null || p.confidence() == null)
            throw invalid("numeric value missing");
        List<BigDecimal> values = List.of(p.expectedValue(), p.lowerBound(), p.upperBound(), p.confidence());
        if (p.expectedValue().signum() < 0 || p.lowerBound().signum() < 0 ||
                p.lowerBound().compareTo(p.expectedValue()) > 0 || p.expectedValue().compareTo(p.upperBound()) > 0)
            throw invalid("negative value or invalid bounds");
        if (p.confidence().compareTo(BigDecimal.ZERO) < 0 || p.confidence().compareTo(BigDecimal.ONE) > 0)
            throw invalid("confidence outside 0..1");
        if (values.stream().anyMatch(v -> !Double.isFinite(v.doubleValue()))) throw invalid("non-finite value");
    }

    private String sanitize(String value, int max) {
        String clean = value == null ? "" : HTML.matcher(value).replaceAll("").trim();
        return clean.substring(0, Math.min(clean.length(), max));
    }

    private InvalidForecastResponseException invalid(String message) {
        return new InvalidForecastResponseException(message);
    }
}
