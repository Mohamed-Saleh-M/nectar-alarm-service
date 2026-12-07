package com.nectar.alarm.asset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Normalised telemetry reading persisted in UTC against a registered {@link Asset}.
 */
@Entity
@Table(name = "readings")
public class Reading {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;

    @Column(nullable = false, length = 64)
    private String metric;

    @Column(name = "reading_value", nullable = false)
    private double readingValue;

    @Column(length = 16)
    private String unit;

    @Column(name = "reading_timestamp", nullable = false)
    private Instant readingTimestamp;

    @Column(name = "ingested_at", nullable = false)
    private Instant ingestedAt;

    protected Reading() {
    }

    public Reading(
            Asset asset,
            String metric,
            double readingValue,
            String unit,
            Instant readingTimestamp,
            Instant ingestedAt) {
        this.asset = asset;
        this.metric = metric;
        this.readingValue = readingValue;
        this.unit = unit;
        this.readingTimestamp = readingTimestamp;
        this.ingestedAt = ingestedAt;
    }

    public Long getId() {
        return id;
    }

    public Asset getAsset() {
        return asset;
    }

    public String getMetric() {
        return metric;
    }

    public double getReadingValue() {
        return readingValue;
    }

    public String getUnit() {
        return unit;
    }

    public Instant getReadingTimestamp() {
        return readingTimestamp;
    }

    public Instant getIngestedAt() {
        return ingestedAt;
    }
}
