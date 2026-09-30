package com.smartpark.domain.forecast.exception;

import lombok.Getter;
import java.time.LocalDate;

@Getter
public class StaleAnalyticsDataException extends RuntimeException {
    private final LocalDate dataThrough;
    private final long warehouseLagDays;
    public StaleAnalyticsDataException(LocalDate dataThrough, long warehouseLagDays) {
        super("Analytics warehouse data is " + warehouseLagDays + " days behind (data through " + dataThrough + ")");
        this.dataThrough = dataThrough; this.warehouseLagDays = warehouseLagDays;
    }
}
