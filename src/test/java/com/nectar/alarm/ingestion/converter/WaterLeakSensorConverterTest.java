package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import org.junit.jupiter.api.Test;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class WaterLeakSensorConverterTest {

    private final WaterLeakSensorConverter converter = new WaterLeakSensorConverter();

    @Test
    void convertsValidPipeDelimitedLeakPayload() {
        List<StandardReading> readings = converter.convert("LEAK-201|2026-12-08T10:15:00Z|1|3.6V");

        Instant expectedTs = Instant.parse("2026-12-08T10:15:00Z");
        assertThat(readings).containsExactly(
                new StandardReading("LEAK-201", expectedTs, "leak", 1.0, null),
                new StandardReading("LEAK-201", expectedTs, "battery", 3.6, "V")
        );
    }

    @Test
    void rejectsWrongFieldCount() {
        assertThatThrownBy(() -> converter.convert("LEAK-201|2026-12-08T10:15:00Z|1"))
                .isInstanceOf(InvalidPayloadException.class)
                .hasMessageContaining("4");
        assertThatThrownBy(() -> converter.convert("LEAK-201|2026-12-08T10:15:00Z|1|3.6V|extra"))
                .isInstanceOf(InvalidPayloadException.class);
    }

    @Test
    void rejectsInvalidLeakStateAndVoltage() {
        assertThatThrownBy(() -> converter.convert("LEAK-201|2026-12-08T10:15:00Z|2|3.6V"))
                .isInstanceOf(InvalidPayloadException.class)
                .hasMessageContaining("leak");
        assertThatThrownBy(() -> converter.convert("LEAK-201|2026-12-08T10:15:00Z|0|3.6"))
                .isInstanceOf(InvalidPayloadException.class)
                .hasMessageContaining("voltage");
    }
}
