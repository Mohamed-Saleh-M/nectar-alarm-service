package com.nectar.alarm.rules;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.asset.Reading;
import com.nectar.alarm.asset.ReadingRepository;
import com.nectar.alarm.ingestion.ReadingListener;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;

/**
 * Evaluates data-driven {@link AlarmRule} definitions on incoming readings, enforcing
 * reading-timestamp duration windows, single active alarm de-duplication, and auto-clear.
 */
@Service
public class RulesEngineService implements ReadingListener {

    private static final Logger log = LoggerFactory.getLogger(RulesEngineService.class);

    private final AlarmRuleRepository alarmRuleRepository;
    private final AlarmRepository alarmRepository;
    private final ReadingRepository readingRepository;
    private final RuleConditionEvaluator evaluator;
    private final List<AlarmLifecycleListener> lifecycleListeners;
    private final Clock clock;

    public RulesEngineService(
            AlarmRuleRepository alarmRuleRepository,
            AlarmRepository alarmRepository,
            ReadingRepository readingRepository,
            RuleConditionEvaluator evaluator,
            List<AlarmLifecycleListener> lifecycleListeners,
            Clock clock) {
        this.alarmRuleRepository = alarmRuleRepository;
        this.alarmRepository = alarmRepository;
        this.readingRepository = readingRepository;
        this.evaluator = evaluator;
        this.lifecycleListeners = lifecycleListeners;
        this.clock = clock;
    }

    @Override
    @Transactional
    public void onReadingStored(Asset asset, Reading reading) {
        evaluate(asset, reading);
    }

    @Transactional
    public void evaluate(Asset asset, Reading reading) {
        List<AlarmRule> matchingRules = alarmRuleRepository
                .findByMetricAndEnabledTrueOrderByIdAsc(reading.getMetric())
                .stream()
                .filter(rule -> rule.getAssetType() == null || rule.getAssetType() == asset.getAssetType())
                .toList();

        if (matchingRules.isEmpty()) {
            return;
        }

        List<Reading> orderedHistory = readingRepository
                .findByAssetIdAndMetricOrderByReadingTimestampDescIdDesc(asset.getId(), reading.getMetric());
        if (orderedHistory.isEmpty()) {
            orderedHistory = List.of(reading);
        }

        for (AlarmRule rule : matchingRules) {
            evaluateRule(asset, rule, orderedHistory);
        }
    }

    private void evaluateRule(Asset asset, AlarmRule rule, List<Reading> orderedHistory) {
        Reading latest = orderedHistory.getFirst();
        boolean latestBreached = evaluator.isBreached(rule, latest.getReadingValue());

        Optional<Alarm> activeAlarm = alarmRepository
                .findByAssetIdAndRuleIdAndStatus(asset.getId(), rule.getId(), AlarmStatus.ACTIVE);

        if (!latestBreached) {
            activeAlarm.ifPresent(alarm -> clearAlarm(asset, rule, alarm, latest));
            return;
        }

        if (activeAlarm.isPresent()) {
            log.debug("Suppressing duplicate alarm for asset={} rule={} (activeAlarmId={})",
                    asset.getId(), rule.getName(), activeAlarm.get().getId());
            return;
        }

        if (!isDurationSatisfied(rule, orderedHistory, latest)) {
            return;
        }

        raiseAlarm(asset, rule, latest);
    }

    private boolean isDurationSatisfied(AlarmRule rule, List<Reading> orderedHistory, Reading latest) {
        if (rule.getDurationSeconds() <= 0) {
            return true;
        }

        Instant contiguousStart = latest.getReadingTimestamp();
        for (Reading candidate : orderedHistory) {
            if (!evaluator.isBreached(rule, candidate.getReadingValue())) {
                break;
            }
            contiguousStart = candidate.getReadingTimestamp();
        }

        long sustainedSeconds = Duration.between(contiguousStart, latest.getReadingTimestamp()).getSeconds();
        return sustainedSeconds >= rule.getDurationSeconds();
    }

    private void raiseAlarm(Asset asset, AlarmRule rule, Reading latest) {
        Instant now = Instant.now(clock);
        String message = buildAlarmMessage(asset, rule, latest);
        Alarm newAlarm = new Alarm(
                asset,
                rule,
                AlarmStatus.ACTIVE,
                rule.getPriority(),
                message,
                latest.getReadingTimestamp(),
                now);

        Alarm saved;
        try {
            saved = alarmRepository.saveAndFlush(newAlarm);
        } catch (DataIntegrityViolationException ex) {
            // Concurrent ingestion raced on the partial unique index; active alarm already exists.
            log.debug("Concurrent active alarm already raised for asset={} rule={}",
                    asset.getId(), rule.getName());
            return;
        }

        log.info("Alarm raised: id={} rule='{}' priority={} asset={} value={} readingTs={}",
                saved.getId(), rule.getName(), rule.getPriority(),
                asset.getId(), latest.getReadingValue(), latest.getReadingTimestamp());

        for (AlarmLifecycleListener listener : lifecycleListeners) {
            listener.onAlarmRaised(saved);
        }
    }

    private void clearAlarm(Asset asset, AlarmRule rule, Alarm alarm, Reading latest) {
        Instant now = Instant.now(clock);
        alarm.clear(now);
        alarmRepository.saveAndFlush(alarm);

        log.info("Alarm cleared: id={} rule='{}' asset={} value={} readingTs={} clearedAt={}",
                alarm.getId(), rule.getName(), asset.getId(),
                latest.getReadingValue(), latest.getReadingTimestamp(), now);

        for (AlarmLifecycleListener listener : lifecycleListeners) {
            listener.onAlarmCleared(alarm);
        }
    }

    private String buildAlarmMessage(Asset asset, AlarmRule rule, Reading latest) {
        String unitSuffix = latest.getUnit() != null ? " " + latest.getUnit() : "";
        return rule.getName() + " on " + asset.getId()
                + " (" + asset.getFullLocation() + "): "
                + latest.getMetric() + "=" + latest.getReadingValue() + unitSuffix;
    }
}
