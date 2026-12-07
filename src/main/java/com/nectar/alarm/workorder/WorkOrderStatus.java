package com.nectar.alarm.workorder;

/**
 * Forward-only CMMS lifecycle statuses: OPEN -> ASSIGNED -> IN_PROGRESS -> CLOSED.
 */
public enum WorkOrderStatus {
    OPEN,
    ASSIGNED,
    IN_PROGRESS,
    CLOSED
}
