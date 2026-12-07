package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class TemperatureSensorConverterTest {

    private final TemperatureSensorConverter converter = new TemperatureSensorConverter(new ObjectMapper());

    @Test
    void convertsValidTemperaturePayloadToUtcReadings() {
        String payload = """
                { "devId": "TMP-101", "ts": 1765000000, "t": 29.4, "bat": 87 }
                """;

        List<StandardReading> readings = converter.convert(payload);

        assertThat(readings).containsExactly(
                new StandardReading("TMP-101", Instant.ofEpochSecond(1765000000L), "temperature", 29.4, "°C"),
                new StandardReading("TMP-101", Instant.ofEpochSecond(1765000000L), "battery", 87.0, "%")
        );
    }

    @Test
    void rejectsMalformedJson() {
        assertThatThrownBy(() -> converter.convert("{not-valid-json"))
                .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void rejectsMissingRequiredFieldsAndOutOfRangeBattery() {
        String missingTemp = """
                { "devId": "TMP-101", "ts": 1765000000, "bat": 87 }
                """;
        String badBattery = """
                { "devId": "TMP-101", "ts": 1765000000, "t": 25.0, "bat": 120 }
                """;

        assertThatThrownBy(() -> converter.convert(missingTemp))
                .isInstanceOf(InvalidPayloadException.class)
                .hasMessageContaining("t");
        assertThatThrownBy(() -> converter.convert(badBattery))
                .isInstanceOf(InvalidPayloadException.class)
                .hasMessageContaining("bat");
    }
}
