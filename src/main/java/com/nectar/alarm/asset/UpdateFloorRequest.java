package com.nectar.alarm.asset;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload to rename a floor and/or update its floor number.
 */
public record UpdateFloorRequest(
        @NotBlank(message = "Floor name is required")
        @Size(max = 120, message = "Floor name must be at most 120 characters")
        String name,

        Integer floorNumber
) {
}
