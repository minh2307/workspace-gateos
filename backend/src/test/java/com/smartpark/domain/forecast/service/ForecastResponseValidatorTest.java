package com.smartpark.domain.forecast.service;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import com.smartpark.domain.forecast.entity.ForecastRequestEntity;
import com.smartpark.domain.forecast.exception.InvalidForecastResponseException;
import com.smartpark.domain.forecast.model.ForecastEnums.ForecastType;
import org.junit.jupiter.api.*;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class ForecastResponseValidatorTest {
    private ForecastResponseValidator validator;
    private ForecastRequestEntity request;

    @BeforeEach
    void setup() {
        ObjectMapper mapper = new ObjectMapper().registerModule(new JavaTimeModule());
        validator = new ForecastResponseValidator(mapper);
        request = ForecastRequestEntity.builder().forecastType(ForecastType.VISITOR_DAILY).parkId(1L)
                .forecastFrom(LocalDate.of(2026, 7, 20)).forecastTo(LocalDate.of(2026, 7, 21)).build();
    }

    @Test
    void acceptsStrictCompleteJsonAndSanitizesHtml() {
        var output = validator.validate(valid("0.8", "100", "2026-07-20", "2026-07-21")
                .replace("safe", "<b>safe</b>"), request);
        assertEquals(2, output.predictions().size());
        assertEquals("safe", output.summary());
    }

    @Test void rejectsInvalidJson() {
        assertThrows(InvalidForecastResponseException.class, () -> validator.validate("{bad", request));
    }
    @Test void rejectsNegativeValue() {
        assertThrows(InvalidForecastResponseException.class, () -> validator.validate(valid("0.8", "-1", "2026-07-20", "2026-07-21"), request));
    }
    @Test void rejectsInvalidConfidence() {
        assertThrows(InvalidForecastResponseException.class, () -> validator.validate(valid("1.2", "100", "2026-07-20", "2026-07-21"), request));
    }
    @Test void rejectsDuplicateDate() {
        assertThrows(InvalidForecastResponseException.class, () -> validator.validate(valid("0.8", "100", "2026-07-20", "2026-07-20"), request));
    }
    @Test void rejectsUnknownFields() {
        assertThrows(InvalidForecastResponseException.class, () -> validator.validate(valid("0.8", "100", "2026-07-20", "2026-07-21").replace("\"summary\"", "\"sql\":\"DROP TABLE x\",\"summary\""), request));
    }

    private String valid(String confidence, String expected, String date1, String date2) {
        return """
                {"forecastType":"VISITOR_DAILY","parkId":1,"predictions":[
                {"date":"%s","expectedValue":%s,"lowerBound":0,"upperBound":200,"confidence":%s,"peakHours":["09:00-11:00"],"riskLevel":"LOW"},
                {"date":"%s","expectedValue":%s,"lowerBound":0,"upperBound":200,"confidence":%s,"peakHours":["15:00-17:00"],"riskLevel":"MEDIUM"}],
                "summary":"safe","recommendations":["review manually"]}
                """.formatted(date1, expected, confidence, date2, expected, confidence);
    }
}
