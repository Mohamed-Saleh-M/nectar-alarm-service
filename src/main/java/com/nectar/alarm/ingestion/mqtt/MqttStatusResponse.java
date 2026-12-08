package com.nectar.alarm.ingestion.mqtt;

/**
 * Reports whether Mosquitto MQTT ingestion/publishing is currently enabled on the server.
 */
public record MqttStatusResponse(
        boolean enabled,
        String brokerUrl,
        String topicPattern
) {
}
