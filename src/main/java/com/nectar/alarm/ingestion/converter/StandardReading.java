package com.nectar.alarm.ingestion.converter;

import java.time.Instant;
import java.util.Objects;

/**
 * Canonical UTC telemetry reading produced by all vendor {@link DeviceMessageConverter} implementations.
 */
public record StandardReading(
        String deviceId,
        Instant timestamp,
        String metric,
        double value,
        String unit
) {
    public StandardReading {
        if (deviceId == null || deviceId.isBlank()) {
            throw new IllegalArgumentException("deviceId must not be blank");
        }
        Objects.requireNonNull(timestamp, "timestamp must not be null");
        if (metric == null || metric.isBlank()) {
            throw new IllegalArgumentException("metric must not be blank");
        }
        if (!Double.isFinite(value)) {
            throw new IllegalArgumentException("value must be finite");
        }
    }
}
