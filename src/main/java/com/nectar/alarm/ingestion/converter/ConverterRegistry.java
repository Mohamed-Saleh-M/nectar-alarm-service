package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Auto-discovers all {@link DeviceMessageConverter} beans and resolves converters by {@code deviceType}.
 */
@Component
public class ConverterRegistry {

    private final Map<String, DeviceMessageConverter> convertersByType;

    public ConverterRegistry(List<DeviceMessageConverter> converters) {
        this.convertersByType = converters.stream()
                .collect(Collectors.toUnmodifiableMap(
                        converter -> normalizeType(converter.supportedDeviceType()),
                        Function.identity(),
                        (first, second) -> {
                            throw new IllegalStateException(
                                    "Duplicate converter registered for deviceType: "
                                            + first.supportedDeviceType());
                        }));
    }

    /**
     * Returns the converter for {@code deviceType} or throws {@link InvalidPayloadException} (HTTP 400).
     */
    public DeviceMessageConverter getRequiredConverter(String deviceType) {
        if (deviceType == null || deviceType.isBlank()) {
            throw new InvalidPayloadException("deviceType path parameter must not be blank");
        }
        String normalized = normalizeType(deviceType);
        DeviceMessageConverter converter = convertersByType.get(normalized);
        if (converter == null) {
            throw new InvalidPayloadException(
                    "Unsupported deviceType '" + deviceType + "'. Supported types: "
                            + convertersByType.keySet().stream().sorted().toList());
        }
        return converter;
    }

    public static String normalizeType(String deviceType) {
        return deviceType.trim().toLowerCase(Locale.ROOT);
    }
}
