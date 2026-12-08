package com.nectar.alarm.asset;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload to create a new room on an existing floor.
 */
public record CreateRoomRequest(
        @NotBlank(message = "Room name is required")
        @Size(max = 120, message = "Room name must be at most 120 characters")
        String name
) {
}
