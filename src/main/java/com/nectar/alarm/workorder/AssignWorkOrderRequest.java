package com.nectar.alarm.workorder;

import jakarta.validation.constraints.NotNull;

/**
 * Request body for assigning an {@code OPEN} work order to a technician.
 */
public record AssignWorkOrderRequest(
        @NotNull(message = "technicianId is required")
        Long technicianId
) {
}
