package com.nectar.alarm.rules;

import com.nectar.alarm.asset.AssetType;
import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * Write-side management of data-driven {@link AlarmRule} definitions.
 */
@Service
public class AlarmRuleService {

    private static final Logger log = LoggerFactory.getLogger(AlarmRuleService.class);

    private final AlarmRuleRepository alarmRuleRepository;

    public AlarmRuleService(AlarmRuleRepository alarmRuleRepository) {
        this.alarmRuleRepository = alarmRuleRepository;
    }

    @Transactional
    public AlarmRuleResponse createRule(CreateAlarmRuleRequest request) {
        double threshold = requireFinite(request.threshold());
        boolean enabled = request.enabled() == null || request.enabled();

        AlarmRule rule = new AlarmRule(
                request.name().trim(),
                request.description().trim(),
                request.metric().trim(),
                request.assetType(),
                request.operator(),
                threshold,
                request.durationSeconds(),
                request.priority(),
                enabled);

        AlarmRule saved = alarmRuleRepository.save(rule);
        log.info("Alarm rule created: id={} name='{}' metric={} operator={} threshold={} durationSeconds={} enabled={}",
                saved.getId(), saved.getName(), saved.getMetric(), saved.getOperator(),
                saved.getThreshold(), saved.getDurationSeconds(), saved.isEnabled());
        return AlarmRuleResponse.from(saved);
    }

    @Transactional
    public AlarmRuleResponse updateRule(Long id, UpdateAlarmRuleRequest request) {
        AlarmRule existing = alarmRuleRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Alarm rule not found: " + id));

        String name = resolveNonBlank(request.name(), existing.getName(), "name");
        String description = resolveNonBlank(request.description(), existing.getDescription(), "description");
        AssetType assetType = Boolean.TRUE.equals(request.clearAssetType())
                ? null
                : (request.assetType() != null ? request.assetType() : existing.getAssetType());
        RuleOperator operator = request.operator() != null ? request.operator() : existing.getOperator();
        double threshold = request.threshold() != null
                ? requireFinite(request.threshold())
                : existing.getThreshold();
        int durationSeconds = request.durationSeconds() != null
                ? request.durationSeconds()
                : existing.getDurationSeconds();
        AlarmPriority priority = request.priority() != null ? request.priority() : existing.getPriority();
        boolean enabled = request.enabled() != null ? request.enabled() : existing.isEnabled();

        existing.update(name, description, assetType, operator, threshold, durationSeconds, priority, enabled);
        AlarmRule saved = alarmRuleRepository.save(existing);
        log.info("Alarm rule updated: id={} name='{}' operator={} threshold={} durationSeconds={} enabled={}",
                saved.getId(), saved.getName(), saved.getOperator(),
                saved.getThreshold(), saved.getDurationSeconds(), saved.isEnabled());
        return AlarmRuleResponse.from(saved);
    }

    private double requireFinite(Double value) {
        if (value == null || !Double.isFinite(value)) {
            throw new InvalidPayloadException("Threshold must be a finite number");
        }
        return value;
    }

    private String resolveNonBlank(String candidate, String fallback, String fieldName) {
        if (candidate == null) {
            return fallback;
        }
        String trimmed = candidate.trim();
        if (trimmed.isEmpty()) {
            throw new InvalidPayloadException("Field '" + fieldName + "' must not be blank");
        }
        return trimmed;
    }
}
