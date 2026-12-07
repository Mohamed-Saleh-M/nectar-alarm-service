package com.nectar.alarm.rules;

import com.nectar.alarm.asset.AssetType;

/**
 * Read-only representation of a data-driven {@link AlarmRule}.
 */
public record AlarmRuleResponse(
        Long id,
        String name,
        String description,
        String metric,
        AssetType assetType,
        RuleOperator operator,
        double threshold,
        int durationSeconds,
        AlarmPriority priority,
        boolean enabled
) {
    public static AlarmRuleResponse from(AlarmRule rule) {
        return new AlarmRuleResponse(
                rule.getId(),
                rule.getName(),
                rule.getDescription(),
                rule.getMetric(),
                rule.getAssetType(),
                rule.getOperator(),
                rule.getThreshold(),
                rule.getDurationSeconds(),
                rule.getPriority(),
                rule.isEnabled());
    }
}
