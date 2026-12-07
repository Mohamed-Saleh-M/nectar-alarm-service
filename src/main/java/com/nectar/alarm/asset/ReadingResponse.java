package com.nectar.alarm.asset;

import java.time.Instant;

/**
 * Standardised UTC reading representation returned by asset telemetry query endpoints.
 */
public record ReadingResponse(
        String deviceId,
        Instant timestamp,
        String metric,
        double value,
        String unit,
        Instant ingestedAt
) {
    public static ReadingResponse from(Reading reading) {
        return new ReadingResponse(
                reading.getAsset().getId(),
                reading.getReadingTimestamp(),
                reading.getMetric(),
                reading.getReadingValue(),
                reading.getUnit(),
                reading.getIngestedAt());
    }
}
