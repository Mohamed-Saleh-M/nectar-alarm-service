package com.nectar.alarm.workorder;

import com.nectar.alarm.rules.AlarmPriority;

import java.time.Instant;

/**
 * Summary API representation of a {@link WorkOrder}.
 */
public record WorkOrderSummaryResponse(
        Long id,
        String title,
        String description,
        WorkOrderType workOrderType,
        String assetId,
        String location,
        AlarmPriority priority,
        WorkOrderStatus status,
        TechnicianResponse assignedTechnician,
        Long linkedAlarmId,
        Instant createdAt,
        Instant closedAt,
        String closingNotes
) {
    public static WorkOrderSummaryResponse from(WorkOrder wo) {
        return new WorkOrderSummaryResponse(
                wo.getId(),
                wo.getTitle(),
                wo.getDescription(),
                wo.getWorkOrderType(),
                wo.getAsset().getId(),
                wo.getLocation(),
                wo.getPriority(),
                wo.getStatus(),
                wo.getTechnician() != null ? TechnicianResponse.from(wo.getTechnician()) : null,
                wo.getAlarm() != null ? wo.getAlarm().getId() : null,
                wo.getCreatedAt(),
                wo.getClosedAt(),
                wo.getClosingNotes());
    }
}
