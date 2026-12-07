package com.nectar.alarm.ingestion.mqtt;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * MQTT subscriber configuration bound from environment variables ({@code APP_MQTT_*}).
 */
@ConfigurationProperties(prefix = "app.mqtt")
public record MqttProperties(
        boolean enabled,
        String brokerUrl,
        String clientId,
        String topic
) {
}
