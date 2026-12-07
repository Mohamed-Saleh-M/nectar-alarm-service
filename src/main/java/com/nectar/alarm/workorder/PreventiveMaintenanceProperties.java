package com.nectar.alarm.workorder;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for scheduled preventive maintenance on FCU assets.
 */
@ConfigurationProperties(prefix = "app.pm")
public record PreventiveMaintenanceProperties(
        String cron,
        int intervalDays
) {
    public int effectiveIntervalDays() {
        return intervalDays > 0 ? intervalDays : 90;
    }
}
