package com.nectar.alarm.ingestion.mqtt;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.ingestion.IngestionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.integration.annotation.ServiceActivator;
import org.springframework.integration.mqtt.support.MqttHeaders;
import org.springframework.messaging.Message;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Consumes device telemetry published to {@code nectar/ingest/{deviceType}} over MQTT
 * and delegates to the shared {@link IngestionService} pipeline.
 */
@Component
@ConditionalOnProperty(name = "app.mqtt.enabled", havingValue = "true")
public class MqttIngestionSubscriber {

    private static final Logger log = LoggerFactory.getLogger(MqttIngestionSubscriber.class);

    private final IngestionService ingestionService;

    public MqttIngestionSubscriber(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @ServiceActivator(inputChannel = "mqttInputChannel")
    public void handleMessage(Message<?> message) {
        String topic = (String) message.getHeaders().get(MqttHeaders.RECEIVED_TOPIC);
        String deviceType = extractDeviceType(topic);
        String payload = extractPayload(message.getPayload());

        if (deviceType == null) {
            log.warn("Rejected MQTT message on invalid topic='{}'", topic);
            return;
        }

        try {
            ingestionService.ingest(deviceType, payload);
        } catch (InvalidPayloadException ex) {
            log.warn("Rejected MQTT payload on topic='{}': {}", topic, ex.getMessage());
        } catch (Exception ex) {
            log.error("Unexpected error processing MQTT message on topic='{}'", topic, ex);
        }
    }

    private String extractDeviceType(String topic) {
        if (topic == null || topic.isBlank()) {
            return null;
        }
        int lastSlash = topic.lastIndexOf('/');
        if (lastSlash < 0 || lastSlash == topic.length() - 1) {
            return null;
        }
        String suffix = topic.substring(lastSlash + 1).trim();
        return suffix.isEmpty() ? null : suffix;
    }

    private String extractPayload(Object raw) {
        if (raw instanceof byte[] bytes) {
            return new String(bytes, StandardCharsets.UTF_8);
        }
        return raw != null ? raw.toString() : "";
    }
}
