package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class ConverterRegistryTest {

    private final ConverterRegistry registry = new ConverterRegistry(List.of(
            new TemperatureSensorConverter(new ObjectMapper()),
            new WaterLeakSensorConverter(),
            new FcuControllerConverter(new ObjectMapper())
    ));

    @Test
    void resolvesRegisteredConvertersCaseInsensitively() {
        assertThat(registry.getRequiredConverter("TEMPERATURE")).isInstanceOf(TemperatureSensorConverter.class);
        assertThat(registry.getRequiredConverter("water-leak")).isInstanceOf(WaterLeakSensorConverter.class);
        assertThat(registry.getRequiredConverter("fcu")).isInstanceOf(FcuControllerConverter.class);
    }

    @Test
    void rejectsUnknownDeviceType() {
        assertThatThrownBy(() -> registry.getRequiredConverter("unknown-vendor"))
                .isInstanceOf(InvalidPayloadException.class)
                .hasMessageContaining("Unsupported deviceType");
    }
}
