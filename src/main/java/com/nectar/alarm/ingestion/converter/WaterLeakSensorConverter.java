package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;

/**
 * Vendor B converter for water leak sensors sending pipe-separated plain text:
 * {@code LEAK-201|2026-12-08T10:15:00Z|1|3.6V}.
 */
@Component
public class WaterLeakSensorConverter implements DeviceMessageConverter {

    public static final String DEVICE_TYPE = "water-leak";
    private static final int EXPECTED_FIELD_COUNT = 4;

    @Override
    public String supportedDeviceType() {
        return DEVICE_TYPE;
    }

    @Override
    public List<StandardReading> convert(String rawPayload) {
        String trimmed = PayloadValidation.requireNonBlankPayload(rawPayload).trim();
        String[] fields = trimmed.split("\\|", -1);
        if (fields.length != EXPECTED_FIELD_COUNT) {
            throw new InvalidPayloadException(
                    "Expected " + EXPECTED_FIELD_COUNT + " pipe-separated fields but got " + fields.length);
        }

        String deviceId = parseDeviceId(fields[0]);
        Instant timestamp = parseIsoTimestamp(fields[1]);
        double leakState = parseLeakState(fields[2]);
        double batteryVoltage = parseVoltage(fields[3]);

        return List.of(
                new StandardReading(deviceId, timestamp, "leak", leakState, null),
                new StandardReading(deviceId, timestamp, "battery", batteryVoltage, "V")
        );
    }

    private String parseDeviceId(String raw) {
        String value = raw.trim();
        if (value.isEmpty()) {
            throw new InvalidPayloadException("Water leak deviceId field must not be blank");
        }
        return value;
    }

    private Instant parseIsoTimestamp(String raw) {
        String value = raw.trim();
        try {
            return OffsetDateTime.parse(value).toInstant();
        } catch (DateTimeParseException ex) {
            throw new InvalidPayloadException("Invalid ISO-8601 timestamp '" + value + "'", ex);
        }
    }

    private double parseLeakState(String raw) {
        String value = raw.trim();
        if ("1".equals(value)) {
            return 1.0;
        }
        if ("0".equals(value)) {
            return 0.0;
        }
        throw new InvalidPayloadException("Invalid leak state '" + value + "'; expected 0 or 1");
    }

    private double parseVoltage(String raw) {
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        if (!normalized.endsWith("V") || normalized.length() < 2) {
            throw new InvalidPayloadException("Invalid battery voltage '" + raw + "'; expected format like 3.6V");
        }
        String numericPart = normalized.substring(0, normalized.length() - 1).trim();
        try {
            double voltage = Double.parseDouble(numericPart);
            if (!Double.isFinite(voltage) || voltage < 0.0) {
                throw new InvalidPayloadException("Battery voltage must be a non-negative finite number");
            }
            return voltage;
        } catch (NumberFormatException ex) {
            throw new InvalidPayloadException("Invalid numeric battery voltage '" + raw + "'", ex);
        }
    }
}
