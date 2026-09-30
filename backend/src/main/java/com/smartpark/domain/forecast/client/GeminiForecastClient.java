package com.smartpark.domain.forecast.client;

import com.smartpark.domain.forecast.model.ForecastFeatureSnapshot;

public interface GeminiForecastClient {
    String forecast(ForecastFeatureSnapshot features, String requestId);
    String modelName();
}
