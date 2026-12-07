package com.nectar.alarm.rules;

import java.time.Instant;

/**
 * API representation of an {@link Alarm} with its asset location and rule metadata.
 */
public record AlarmResponse(
        Long id,
        String assetId,
        String location,
        Long ruleId,
        String ruleName,
        AlarmStatus status,
        AlarmPriority priority,
        String message,
        Instant triggeredReadingTimestamp,
        Instant raisedAt,
        Instant clearedAt
) {
    public static AlarmResponse from(Alarm alarm) {
        return new AlarmResponse(
                alarm.getId(),
                alarm.getAsset().getId(),
                alarm.getAsset().getFullLocation(),
                alarm.getRule().getId(),
                alarm.getRule().getName(),
                alarm.getStatus(),
                alarm.getPriority(),
                alarm.getMessage(),
                alarm.getTriggeredReadingTs(),
                alarm.getRaisedAt(),
                alarm.getClearedAt());
    }
}
