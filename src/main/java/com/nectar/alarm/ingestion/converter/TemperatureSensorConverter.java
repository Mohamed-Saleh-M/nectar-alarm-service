package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.DateTimeException;
import java.time.Instant;
import java.util.List;

/**
 * Vendor A converter for temperature sensors sending JSON payloads:
 * {@code { "devId": "TMP-101", "ts": 1765000000, "t": 29.4, "bat": 87 }}.
 */
@Component
public class TemperatureSensorConverter implements DeviceMessageConverter {

    public static final String DEVICE_TYPE = "temperature";

    private final ObjectMapper objectMapper;

    public TemperatureSensorConverter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String supportedDeviceType() {
        return DEVICE_TYPE;
    }

    @Override
    public List<StandardReading> convert(String rawPayload) {
        JsonNode root = PayloadValidation.parseJsonObject(objectMapper, rawPayload);

        String deviceId = PayloadValidation.requireNonBlankText(root, "devId");
        long epochSeconds = PayloadValidation.requireIntegralNumber(root, "ts");
        if (epochSeconds < 0) {
            throw new InvalidPayloadException("Field 'ts' must be a non-negative Unix timestamp in seconds");
        }
        double temperature = PayloadValidation.requireFiniteNumber(root, "t");
        double battery = PayloadValidation.requireFiniteNumber(root, "bat");
        if (battery < 0.0 || battery > 100.0) {
            throw new InvalidPayloadException("Field 'bat' must be between 0 and 100");
        }

        Instant timestamp;
        try {
            timestamp = Instant.ofEpochSecond(epochSeconds);
        } catch (DateTimeException ex) {
            throw new InvalidPayloadException("Invalid Unix epoch timestamp 'ts': " + epochSeconds, ex);
        }
        return List.of(
                new StandardReading(deviceId, timestamp, "temperature", temperature, "°C"),
                new StandardReading(deviceId, timestamp, "battery", battery, "%")
        );
    }
}
