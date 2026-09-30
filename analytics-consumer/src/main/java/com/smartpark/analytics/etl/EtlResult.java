package com.smartpark.analytics.etl;

public record EtlResult(boolean duplicate, int factRows) {
    public static EtlResult duplicateEvent() {
        return new EtlResult(true, 0);
    }

    public static EtlResult inserted(int factRows) {
        return new EtlResult(false, factRows);
    }
}
