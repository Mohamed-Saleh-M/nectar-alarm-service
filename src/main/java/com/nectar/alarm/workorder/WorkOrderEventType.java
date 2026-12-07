package com.nectar.alarm.workorder;

/**
 * Audit event categories stored in {@link WorkOrderHistory}.
 */
public enum WorkOrderEventType {
    CREATED,
    PREVENTIVE_CREATED,
    ASSIGNED,
    STARTED,
    ALARM_CLEARED_NOTE,
    CLOSED
}
