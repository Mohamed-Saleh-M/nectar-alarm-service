package com.nectar.alarm.ingestion.mqtt;

import java.time.Instant;

/**
 * Confirmation returned when a telemetry payload is published to an MQTT ingestion topic.
 */
public record MqttPublishResult(
        String topic,
        String deviceType,
        Instant publishedAt,
        String status
) {
}
