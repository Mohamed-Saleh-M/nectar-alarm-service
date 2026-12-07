package com.nectar.alarm.workorder;

import jakarta.validation.constraints.NotBlank;

/**
 * Request body for closing an {@code IN_PROGRESS} work order with technician notes.
 */
public record CloseWorkOrderRequest(
        @NotBlank(message = "Closing notes are required")
        String notes
) {
}
