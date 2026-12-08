package com.nectar.alarm.asset;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload to create a top-level facility (building) adhering to the {@code buildings} schema.
 */
public record CreateBuildingRequest(
        @NotBlank(message = "Facility name is required")
        @Size(max = 120, message = "Facility name must be at most 120 characters")
        String name
) {
}
