package com.nectar.alarm.rules;

import com.nectar.alarm.asset.AssetType;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * Request body for creating a new data-driven {@link AlarmRule}.
 */
public record CreateAlarmRuleRequest(
        @NotBlank(message = "Rule name is required")
        String name,
        @NotBlank(message = "Rule description is required")
        String description,
        @NotBlank(message = "Metric is required")
        String metric,
        AssetType assetType,
        @NotNull(message = "Operator is required")
        RuleOperator operator,
        @NotNull(message = "Threshold is required")
        Double threshold,
        @Min(value = 0, message = "durationSeconds must be >= 0")
        int durationSeconds,
        @NotNull(message = "Priority is required")
        AlarmPriority priority,
        Boolean enabled
) {
}
