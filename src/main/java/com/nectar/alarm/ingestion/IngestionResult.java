package com.nectar.alarm.ingestion;

import com.nectar.alarm.ingestion.converter.StandardReading;

import java.time.Instant;
import java.util.List;

/**
 * Response summary returned after a raw device message is normalised and stored.
 */
public record IngestionResult(
        String deviceId,
        String deviceType,
        Instant ingestedAt,
        List<StandardReading> readings
) {
}
