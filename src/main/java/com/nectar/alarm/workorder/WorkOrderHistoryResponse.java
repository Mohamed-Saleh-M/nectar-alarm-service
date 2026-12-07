package com.nectar.alarm.workorder;

import java.time.Instant;

/**
 * Chronological audit log entry for a {@link WorkOrder}.
 */
public record WorkOrderHistoryResponse(
        Long id,
        WorkOrderEventType eventType,
        String note,
        String actor,
        Instant createdAt
) {
    public static WorkOrderHistoryResponse from(WorkOrderHistory entry) {
        return new WorkOrderHistoryResponse(
                entry.getId(),
                entry.getEventType(),
                entry.getNote(),
                entry.getActor(),
                entry.getCreatedAt());
    }
}
