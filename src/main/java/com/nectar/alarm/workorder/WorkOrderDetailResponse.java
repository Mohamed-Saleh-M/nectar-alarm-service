package com.nectar.alarm.workorder;

import com.nectar.alarm.rules.AlarmPriority;

import java.time.Instant;
import java.util.List;

/**
 * Detailed API representation of a {@link WorkOrder} including its full audit history.
 */
public record WorkOrderDetailResponse(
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
        String closingNotes,
        List<WorkOrderHistoryResponse> history
) {
    public static WorkOrderDetailResponse from(WorkOrder wo, List<WorkOrderHistory> entries) {
        return new WorkOrderDetailResponse(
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
                wo.getClosingNotes(),
                entries.stream().map(WorkOrderHistoryResponse::from).toList());
    }
}
