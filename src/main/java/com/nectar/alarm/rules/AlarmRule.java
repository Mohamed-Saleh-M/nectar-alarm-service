package com.nectar.alarm.rules;

import com.nectar.alarm.asset.AssetType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/**
 * Data-driven rule definition stored in PostgreSQL so rules can be added without code changes.
 */
@Entity
@Table(name = "alarm_rules")
public class AlarmRule {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, length = 500)
    private String description;

    @Column(nullable = false, length = 64)
    private String metric;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", length = 40)
    private AssetType assetType;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private RuleOperator operator;

    @Column(nullable = false)
    private double threshold;

    @Column(name = "duration_seconds", nullable = false)
    private int durationSeconds;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlarmPriority priority;

    @Column(nullable = false)
    private boolean enabled;

    protected AlarmRule() {
    }

    public AlarmRule(
            String name,
            String description,
            String metric,
            AssetType assetType,
            RuleOperator operator,
            double threshold,
            int durationSeconds,
            AlarmPriority priority,
            boolean enabled) {
        this.name = name;
        this.description = description;
        this.metric = metric;
        this.assetType = assetType;
        this.operator = operator;
        this.threshold = threshold;
        this.durationSeconds = durationSeconds;
        this.priority = priority;
        this.enabled = enabled;
    }

    public Long getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public String getDescription() {
        return description;
    }

    public String getMetric() {
        return metric;
    }

    public AssetType getAssetType() {
        return assetType;
    }

    public RuleOperator getOperator() {
        return operator;
    }

    public double getThreshold() {
        return threshold;
    }

    public int getDurationSeconds() {
        return durationSeconds;
    }

    public AlarmPriority getPriority() {
        return priority;
    }

    public boolean isEnabled() {
        return enabled;
    }

    public void update(
            String name,
            String description,
            AssetType assetType,
            RuleOperator operator,
            double threshold,
            int durationSeconds,
            AlarmPriority priority,
            boolean enabled) {
        this.name = name;
        this.description = description;
        this.assetType = assetType;
        this.operator = operator;
        this.threshold = threshold;
        this.durationSeconds = durationSeconds;
        this.priority = priority;
        this.enabled = enabled;
    }
}
