package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

/**
 * Shared validation and JSON parsing helpers used across vendor {@link DeviceMessageConverter} implementations.
 */
final class PayloadValidation {

    private PayloadValidation() {
    }

    static String requireNonBlankPayload(String rawPayload) {
        if (rawPayload == null || rawPayload.isBlank()) {
            throw new InvalidPayloadException("Raw payload must not be empty");
        }
        return rawPayload;
    }

    static JsonNode parseJsonObject(ObjectMapper objectMapper, String rawPayload) {
        requireNonBlankPayload(rawPayload);
        try {
            JsonNode root = objectMapper.readTree(rawPayload);
            if (root == null || !root.isObject()) {
                throw new InvalidPayloadException("Payload must be a JSON object");
            }
            return root;
        } catch (JacksonException ex) {
            throw new InvalidPayloadException("Malformed JSON payload: " + ex.getOriginalMessage(), ex);
        }
    }

    static String requireNonBlankText(JsonNode node, String fieldName) {
        JsonNode field = node.get(fieldName);
        if (field == null || !field.isString() || field.asString().isBlank()) {
            throw new InvalidPayloadException("Missing or blank string field '" + fieldName + "'");
        }
        return field.asString().trim();
    }

    static long requireIntegralNumber(JsonNode node, String fieldName) {
        JsonNode field = node.get(fieldName);
        if (field == null || !field.isIntegralNumber()) {
            throw new InvalidPayloadException("Missing or invalid integer field '" + fieldName + "'");
        }
        return field.asLong();
    }

    static double requireFiniteNumber(JsonNode node, String fieldName) {
        JsonNode field = node.get(fieldName);
        if (field == null || !field.isNumber()) {
            throw new InvalidPayloadException("Missing or invalid numeric field '" + fieldName + "'");
        }
        double value = field.asDouble();
        if (!Double.isFinite(value)) {
            throw new InvalidPayloadException("Field '" + fieldName + "' must be a finite number");
        }
        return value;
    }
}
