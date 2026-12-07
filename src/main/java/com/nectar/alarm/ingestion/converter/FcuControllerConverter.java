package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;

/**
 * Vendor C converter for FCU controllers sending 3-byte hex payloads in JSON:
 * {@code { "serial": "FCU-301", "time": "2026-12-08 10:15:00", "data": "01001A" }}.
 *
 * <p>Device timestamps carry no offset and are interpreted as Gulf Standard Time (UTC+4).
 */
@Component
public class FcuControllerConverter implements DeviceMessageConverter {

    public static final String DEVICE_TYPE = "fcu";

    private static final ZoneOffset GST_OFFSET = ZoneOffset.ofHours(4);
    private static final DateTimeFormatter DEVICE_TIME_FORMAT =
            DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm:ss");
    private static final Pattern THREE_BYTE_HEX = Pattern.compile("^[0-9a-fA-F]{6}$");

    private final ObjectMapper objectMapper;

    public FcuControllerConverter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    @Override
    public String supportedDeviceType() {
        return DEVICE_TYPE;
    }

    @Override
    public List<StandardReading> convert(String rawPayload) {
        JsonNode root = PayloadValidation.parseJsonObject(objectMapper, rawPayload);

        String deviceId = PayloadValidation.requireNonBlankText(root, "serial");
        Instant timestamp = parseGstTimestamp(PayloadValidation.requireNonBlankText(root, "time"));
        byte[] bytes = parseThreeByteHex(PayloadValidation.requireNonBlankText(root, "data"));

        int fanState = Byte.toUnsignedInt(bytes[0]);
        if (fanState != 0 && fanState != 1) {
            throw new InvalidPayloadException(
                    "Invalid FCU fan state byte 0x" + String.format("%02X", fanState) + "; expected 00 or 01");
        }
        int faultCode = Byte.toUnsignedInt(bytes[1]);
        int setpoint = Byte.toUnsignedInt(bytes[2]);

        return List.of(
                new StandardReading(deviceId, timestamp, "fan_state", fanState, null),
                new StandardReading(deviceId, timestamp, "fault_code", faultCode, null),
                new StandardReading(deviceId, timestamp, "setpoint", setpoint, "°C")
        );
    }

    private Instant parseGstTimestamp(String rawTime) {
        try {
            return LocalDateTime.parse(rawTime, DEVICE_TIME_FORMAT)
                    .atOffset(GST_OFFSET)
                    .toInstant();
        } catch (DateTimeParseException ex) {
            throw new InvalidPayloadException(
                    "Invalid FCU timestamp '" + rawTime + "'; expected yyyy-MM-dd HH:mm:ss", ex);
        }
    }

    private byte[] parseThreeByteHex(String hex) {
        if (!THREE_BYTE_HEX.matcher(hex).matches()) {
            throw new InvalidPayloadException(
                    "Invalid FCU hex payload '" + hex + "'; expected exactly 6 hex characters (3 bytes)");
        }
        return HexFormat.of().parseHex(hex);
    }
}
