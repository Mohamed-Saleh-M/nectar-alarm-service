package com.nectar.alarm.rules;

import com.nectar.alarm.asset.AssetType;
import jakarta.validation.constraints.Min;

/**
 * Partial update request for modifying an existing {@link AlarmRule}.
 */
public record UpdateAlarmRuleRequest(
        String name,
        String description,
        AssetType assetType,
        Boolean clearAssetType,
        RuleOperator operator,
        Double threshold,
        @Min(value = 0, message = "durationSeconds must be >= 0")
        Integer durationSeconds,
        AlarmPriority priority,
        Boolean enabled
) {
}
