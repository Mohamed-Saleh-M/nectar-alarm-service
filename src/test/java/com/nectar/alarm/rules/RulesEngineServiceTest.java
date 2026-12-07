package com.nectar.alarm.rules;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.asset.AssetType;
import com.nectar.alarm.asset.Building;
import com.nectar.alarm.asset.Floor;
import com.nectar.alarm.asset.Reading;
import com.nectar.alarm.asset.ReadingRepository;
import com.nectar.alarm.asset.Room;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class RulesEngineServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-08T12:00:00Z");

    @Mock
    private AlarmRuleRepository alarmRuleRepository;
    @Mock
    private AlarmRepository alarmRepository;
    @Mock
    private ReadingRepository readingRepository;
    @Mock
    private AlarmLifecycleListener lifecycleListener;

    private RulesEngineService rulesEngine;
    private Asset tempAsset;
    private Asset leakAsset;
    private AlarmRule highTempRule;

    @BeforeEach
    void setUp() {
        rulesEngine = new RulesEngineService(
                alarmRuleRepository,
                alarmRepository,
                readingRepository,
                new RuleConditionEvaluator(),
                List.of(lifecycleListener),
                Clock.fixed(FIXED_NOW, java.time.ZoneOffset.UTC));

        Building tower = new Building("Marina Tower");
        Floor floor1 = new Floor(tower, "Floor 1", 1);
        Room meetingRoom = new Room(floor1, "Meeting Room A");
        Room pantry = new Room(floor1, "Pantry");

        tempAsset = new Asset("TMP-101", meetingRoom, AssetType.TEMPERATURE_SENSOR, "temperature", "Temp 1", FIXED_NOW);
        leakAsset = new Asset("LEAK-201", pantry, AssetType.WATER_LEAK_SENSOR, "water-leak", "Leak 1", FIXED_NOW);

        highTempRule = new AlarmRule(
                "High temperature", "Temp > 28C for 5m",
                "temperature", null, RuleOperator.GT, 28.0, 300, AlarmPriority.MEDIUM, true);
        ReflectionTestUtils.setField(highTempRule, "id", 1L);
    }

    @Test
    void doesNotRaiseHighTemperatureAlarmBeforeFiveMinutesOfReadingTimestamps() {
        Instant t0 = Instant.parse("2026-12-08T10:00:00Z");
        Reading r1 = new Reading(tempAsset, "temperature", 29.0, "°C", t0, FIXED_NOW);
        Reading r2 = new Reading(tempAsset, "temperature", 29.5, "°C", t0.plusSeconds(240), FIXED_NOW);

        when(alarmRuleRepository.findByMetricAndEnabledTrueOrderByIdAsc("temperature"))
                .thenReturn(List.of(highTempRule));
        when(readingRepository.findByAssetIdAndMetricOrderByReadingTimestampDescIdDesc("TMP-101", "temperature"))
                .thenReturn(List.of(r2, r1));
        when(alarmRepository.findByAssetIdAndRuleIdAndStatus("TMP-101", 1L, AlarmStatus.ACTIVE))
                .thenReturn(Optional.empty());

        rulesEngine.evaluate(tempAsset, r2);

        verify(alarmRepository, never()).saveAndFlush(any());
        verify(lifecycleListener, never()).onAlarmRaised(any());
    }

    @Test
    void raisesHighTemperatureAlarmWhenReadingTimestampsSpanFiveMinutes() {
        Instant t0 = Instant.parse("2026-12-08T10:00:00Z");
        Reading r1 = new Reading(tempAsset, "temperature", 29.0, "°C", t0, FIXED_NOW);
        Reading r2 = new Reading(tempAsset, "temperature", 29.5, "°C", t0.plusSeconds(300), FIXED_NOW);

        when(alarmRuleRepository.findByMetricAndEnabledTrueOrderByIdAsc("temperature"))
                .thenReturn(List.of(highTempRule));
        when(readingRepository.findByAssetIdAndMetricOrderByReadingTimestampDescIdDesc("TMP-101", "temperature"))
                .thenReturn(List.of(r2, r1));
        when(alarmRepository.findByAssetIdAndRuleIdAndStatus("TMP-101", 1L, AlarmStatus.ACTIVE))
                .thenReturn(Optional.empty());
        when(alarmRepository.saveAndFlush(any(Alarm.class))).thenAnswer(inv -> {
            Alarm a = inv.getArgument(0);
            ReflectionTestUtils.setField(a, "id", 10L);
            return a;
        });

        rulesEngine.evaluate(tempAsset, r2);

        verify(alarmRepository, times(1)).saveAndFlush(any(Alarm.class));
        verify(lifecycleListener, times(1)).onAlarmRaised(any(Alarm.class));
    }

    @Test
    void outOfOrderNormalReadingInterruptsFiveMinuteBreachWindow() {
        Instant t0 = Instant.parse("2026-12-08T10:00:00Z");
        Reading r1 = new Reading(tempAsset, "temperature", 29.0, "°C", t0, FIXED_NOW);
        Reading normalMid = new Reading(tempAsset, "temperature", 26.0, "°C", t0.plusSeconds(180), FIXED_NOW);
        Reading r2 = new Reading(tempAsset, "temperature", 29.5, "°C", t0.plusSeconds(300), FIXED_NOW);

        when(alarmRuleRepository.findByMetricAndEnabledTrueOrderByIdAsc("temperature"))
                .thenReturn(List.of(highTempRule));
        when(readingRepository.findByAssetIdAndMetricOrderByReadingTimestampDescIdDesc("TMP-101", "temperature"))
                .thenReturn(List.of(r2, normalMid, r1));
        when(alarmRepository.findByAssetIdAndRuleIdAndStatus("TMP-101", 1L, AlarmStatus.ACTIVE))
                .thenReturn(Optional.empty());

        rulesEngine.evaluate(tempAsset, r2);

        verify(alarmRepository, never()).saveAndFlush(any());
    }

    @Test
    void preventsDuplicateActiveAlarmWhenRuleKeepsFailing() {
        Instant t0 = Instant.parse("2026-12-08T10:00:00Z");
        Reading latest = new Reading(tempAsset, "temperature", 30.0, "°C", t0.plusSeconds(360), FIXED_NOW);
        Alarm existing = new Alarm(tempAsset, highTempRule, AlarmStatus.ACTIVE, AlarmPriority.MEDIUM, "msg", t0, FIXED_NOW);
        ReflectionTestUtils.setField(existing, "id", 10L);

        when(alarmRuleRepository.findByMetricAndEnabledTrueOrderByIdAsc("temperature"))
                .thenReturn(List.of(highTempRule));
        when(readingRepository.findByAssetIdAndMetricOrderByReadingTimestampDescIdDesc("TMP-101", "temperature"))
                .thenReturn(List.of(latest));
        when(alarmRepository.findByAssetIdAndRuleIdAndStatus("TMP-101", 1L, AlarmStatus.ACTIVE))
                .thenReturn(Optional.of(existing));

        rulesEngine.evaluate(tempAsset, latest);

        verify(alarmRepository, never()).saveAndFlush(any());
        verify(lifecycleListener, never()).onAlarmRaised(any());
    }

    @Test
    void autoClearsActiveAlarmWhenReadingsReturnToNormal() {
        Instant t0 = Instant.parse("2026-12-08T10:00:00Z");
        Reading normal = new Reading(tempAsset, "temperature", 24.5, "°C", t0.plusSeconds(420), FIXED_NOW);
        Alarm existing = new Alarm(tempAsset, highTempRule, AlarmStatus.ACTIVE, AlarmPriority.MEDIUM, "msg", t0, FIXED_NOW);
        ReflectionTestUtils.setField(existing, "id", 10L);

        when(alarmRuleRepository.findByMetricAndEnabledTrueOrderByIdAsc("temperature"))
                .thenReturn(List.of(highTempRule));
        when(readingRepository.findByAssetIdAndMetricOrderByReadingTimestampDescIdDesc("TMP-101", "temperature"))
                .thenReturn(List.of(normal));
        when(alarmRepository.findByAssetIdAndRuleIdAndStatus("TMP-101", 1L, AlarmStatus.ACTIVE))
                .thenReturn(Optional.of(existing));

        rulesEngine.evaluate(tempAsset, normal);

        assertThat(existing.getStatus()).isEqualTo(AlarmStatus.CLEARED);
        assertThat(existing.getClearedAt()).isEqualTo(FIXED_NOW);
        verify(alarmRepository).saveAndFlush(existing);
        verify(lifecycleListener).onAlarmCleared(existing);
    }

    @Test
    void appliesLowBatteryThresholdByAssetType() {
        AlarmRule tempBatteryRule = new AlarmRule(
                "Low battery", "Temp < 20%", "battery", AssetType.TEMPERATURE_SENSOR,
                RuleOperator.LT, 20.0, 0, AlarmPriority.LOW, true);
        ReflectionTestUtils.setField(tempBatteryRule, "id", 4L);

        AlarmRule leakBatteryRule = new AlarmRule(
                "Low battery", "Leak < 3.0V", "battery", AssetType.WATER_LEAK_SENSOR,
                RuleOperator.LT, 3.0, 0, AlarmPriority.LOW, true);
        ReflectionTestUtils.setField(leakBatteryRule, "id", 5L);

        Reading healthyLeakBattery = new Reading(leakAsset, "battery", 3.6, "V", FIXED_NOW, FIXED_NOW);

        when(alarmRuleRepository.findByMetricAndEnabledTrueOrderByIdAsc("battery"))
                .thenReturn(List.of(tempBatteryRule, leakBatteryRule));
        when(readingRepository.findByAssetIdAndMetricOrderByReadingTimestampDescIdDesc("LEAK-201", "battery"))
                .thenReturn(List.of(healthyLeakBattery));
        when(alarmRepository.findByAssetIdAndRuleIdAndStatus("LEAK-201", 5L, AlarmStatus.ACTIVE))
                .thenReturn(Optional.empty());

        rulesEngine.evaluate(leakAsset, healthyLeakBattery);

        // Must NOT trigger the < 20% temperature rule on 3.6V leak sensor
        verify(alarmRepository, never()).saveAndFlush(any());
    }
}
