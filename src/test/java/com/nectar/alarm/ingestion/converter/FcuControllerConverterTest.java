package com.nectar.alarm.ingestion.converter;

import com.nectar.alarm.common.InvalidPayloadException;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;

import java.time.Instant;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class FcuControllerConverterTest {

    private final FcuControllerConverter converter = new FcuControllerConverter(new ObjectMapper());

    @Test
    void convertsGstTimestampToUtcAndDecodesThreeHexBytes() {
        String payload = """
                { "serial": "FCU-301", "time": "2026-12-08 10:15:00", "data": "01001A" }
                """;

        List<StandardReading> readings = converter.convert(payload);

        // 10:15:00 GST (UTC+4) -> 06:15:00Z UTC
        Instant expectedUtc = Instant.parse("2026-12-08T06:15:00Z");
        assertThat(readings).containsExactly(
                new StandardReading("FCU-301", expectedUtc, "fan_state", 1.0, null),
                new StandardReading("FCU-301", expectedUtc, "fault_code", 0.0, null),
                new StandardReading("FCU-301", expectedUtc, "setpoint", 26.0, "°C")
        );
    }

    @Test
    void decodesNonZeroFaultCode() {
        String payload = """
                { "serial": "FCU-302", "time": "2026-12-08 10:15:00", "data": "000516" }
                """;

        List<StandardReading> readings = converter.convert(payload);

        assertThat(readings).extracting(StandardReading::metric, StandardReading::value)
                .containsExactly(
                        org.assertj.core.groups.Tuple.tuple("fan_state", 0.0),
                        org.assertj.core.groups.Tuple.tuple("fault_code", 5.0),
                        org.assertj.core.groups.Tuple.tuple("setpoint", 22.0)
                );
    }

    @Test
    void rejectsInvalidHexAndInvalidFanByte() {
        String invalidHex = """
                { "serial": "FCU-301", "time": "2026-12-08 10:15:00", "data": "01ZZ1A" }
                """;
        String shortHex = """
                { "serial": "FCU-301", "time": "2026-12-08 10:15:00", "data": "0100" }
                """;
        String invalidFan = """
                { "serial": "FCU-301", "time": "2026-12-08 10:15:00", "data": "02001A" }
                """;

        assertThatThrownBy(() -> converter.convert(invalidHex)).isInstanceOf(InvalidPayloadException.class);
        assertThatThrownBy(() -> converter.convert(shortHex)).isInstanceOf(InvalidPayloadException.class);
        assertThatThrownBy(() -> converter.convert(invalidFan)).isInstanceOf(InvalidPayloadException.class);
    }
}
