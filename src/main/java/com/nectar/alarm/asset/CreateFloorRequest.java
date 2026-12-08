package com.nectar.alarm.asset;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.util.List;

/**
 * Request payload to create a new floor (and optional initial rooms) under a building.
 */
public record CreateFloorRequest(
        @NotBlank(message = "Building name is required")
        @Size(max = 120, message = "Building name must be at most 120 characters")
        String building,

        @NotBlank(message = "Floor name is required")
        @Size(max = 120, message = "Floor name must be at most 120 characters")
        String name,

        Integer floorNumber,

        List<@NotBlank(message = "Room name must not be blank")
             @Size(max = 120, message = "Room name must be at most 120 characters") String> rooms
) {
}
