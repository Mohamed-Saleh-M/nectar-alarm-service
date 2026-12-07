package com.nectar.alarm.rules;

import com.nectar.alarm.asset.Asset;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Raised condition for an {@link Asset} when an {@link AlarmRule} is violated.
 */
@Entity
@Table(name = "alarms")
public class Alarm {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "rule_id", nullable = false)
    private AlarmRule rule;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlarmStatus status;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlarmPriority priority;

    @Column(nullable = false, length = 500)
    private String message;

    @Column(name = "triggered_reading_ts", nullable = false)
    private Instant triggeredReadingTs;

    @Column(name = "raised_at", nullable = false)
    private Instant raisedAt;

    @Column(name = "cleared_at")
    private Instant clearedAt;

    protected Alarm() {
    }

    public Alarm(
            Asset asset,
            AlarmRule rule,
            AlarmStatus status,
            AlarmPriority priority,
            String message,
            Instant triggeredReadingTs,
            Instant raisedAt) {
        this.asset = asset;
        this.rule = rule;
        this.status = status;
        this.priority = priority;
        this.message = message;
        this.triggeredReadingTs = triggeredReadingTs;
        this.raisedAt = raisedAt;
    }

    public Long getId() {
        return id;
    }

    public Asset getAsset() {
        return asset;
    }

    public AlarmRule getRule() {
        return rule;
    }

    public AlarmStatus getStatus() {
        return status;
    }

    public AlarmPriority getPriority() {
        return priority;
    }

    public String getMessage() {
        return message;
    }

    public Instant getTriggeredReadingTs() {
        return triggeredReadingTs;
    }

    public Instant getRaisedAt() {
        return raisedAt;
    }

    public Instant getClearedAt() {
        return clearedAt;
    }

    public void clear(Instant clearedAt) {
        this.status = AlarmStatus.CLEARED;
        this.clearedAt = clearedAt;
    }
}
