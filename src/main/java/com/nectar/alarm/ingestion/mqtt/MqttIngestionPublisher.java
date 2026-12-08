package com.nectar.alarm.ingestion.mqtt;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.InvalidStateTransitionException;
import com.nectar.alarm.ingestion.converter.ConverterRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.integration.mqtt.support.MqttHeaders;
import org.springframework.messaging.Message;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.Instant;

/**
 * Publishes simulated telemetry payloads to Eclipse Mosquitto so the UI or external tools
 * can exercise the end-to-end MQTT ingestion pipeline without native TCP browser sockets.
 */
@Service
@EnableConfigurationProperties(MqttProperties.class)
public class MqttIngestionPublisher {

    private static final Logger log = LoggerFactory.getLogger(MqttIngestionPublisher.class);

    private final MqttProperties properties;
    private final ObjectProvider<MessageChannel> mqttOutputChannelProvider;
    private final Clock clock;

    public MqttIngestionPublisher(
            MqttProperties properties,
            @Qualifier("mqttOutputChannel") ObjectProvider<MessageChannel> mqttOutputChannelProvider,
            Clock clock) {
        this.properties = properties;
        this.mqttOutputChannelProvider = mqttOutputChannelProvider;
        this.clock = clock;
    }

    public MqttStatusResponse status() {
        return new MqttStatusResponse(
                properties.enabled(),
                properties.brokerUrl(),
                properties.topic());
    }

    public MqttPublishResult publish(String deviceType, String rawPayload) {
        MessageChannel outputChannel = mqttOutputChannelProvider.getIfAvailable();
        if (!properties.enabled() || outputChannel == null) {
            throw new InvalidStateTransitionException(
                    "MQTT ingestion is disabled on this server (set APP_MQTT_ENABLED=true)");
        }
        if (deviceType == null || deviceType.isBlank()) {
            throw new InvalidPayloadException("deviceType path parameter must not be blank");
        }
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new InvalidPayloadException("MQTT payload must not be blank");
        }

        String normalizedType = ConverterRegistry.normalizeType(deviceType);
        String topic = resolveTargetTopic(normalizedType);

        Message<String> message = MessageBuilder.withPayload(rawPayload)
                .setHeader(MqttHeaders.TOPIC, topic)
                .build();
        try {
            outputChannel.send(message);
        } catch (Exception ex) {
            log.warn("Failed to publish MQTT telemetry to topic='{}': {}", topic, ex.getMessage());
            throw new InvalidStateTransitionException(
                    "Failed to publish message to MQTT broker (" + properties.brokerUrl() + "): " + ex.getMessage());
        }

        Instant publishedAt = Instant.now(clock);
        log.info("Published simulated telemetry to MQTT topic={} (deviceType={})", topic, normalizedType);
        return new MqttPublishResult(topic, normalizedType, publishedAt, "PUBLISHED");
    }

    private String resolveTargetTopic(String deviceType) {
        String configured = properties.topic();
        if (configured == null || configured.isBlank()) {
            return "nectar/ingest/" + deviceType;
        }
        String trimmed = configured.trim();
        if (trimmed.endsWith("/+") || trimmed.endsWith("/#")) {
            return trimmed.substring(0, trimmed.length() - 1) + deviceType;
        }
        if (trimmed.endsWith("/")) {
            return trimmed + deviceType;
        }
        return "nectar/ingest/" + deviceType;
    }
}
