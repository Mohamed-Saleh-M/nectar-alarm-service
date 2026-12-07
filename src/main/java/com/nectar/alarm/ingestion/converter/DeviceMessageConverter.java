package com.nectar.alarm.ingestion.converter;

import java.util.List;

/**
 * Strategy interface for converting a vendor-specific raw payload into one or more
 * {@link StandardReading} entries in UTC.
 *
 * <p>To onboard a new vendor, implement this interface as a Spring {@code @Component}
 * without modifying the core ingestion pipeline or controllers.
 */
public interface DeviceMessageConverter {

    /**
     * Canonical {@code deviceType} slug handled by this converter (e.g. {@code "temperature"}).
     */
    String supportedDeviceType();

    /**
     * Parses and validates a raw device message into normalised UTC readings.
     *
     * @throws com.nectar.alarm.common.InvalidPayloadException when the payload is malformed or invalid
     */
    List<StandardReading> convert(String rawPayload);
}
