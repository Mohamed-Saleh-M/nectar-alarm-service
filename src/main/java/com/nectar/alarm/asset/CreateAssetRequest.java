package com.nectar.alarm.asset;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

/**
 * Request payload to register a new physical asset inside an existing room.
 */
public record CreateAssetRequest(
        @NotBlank(message = "Asset ID is required")
        @Size(max = 64, message = "Asset ID must be at most 64 characters")
        @Pattern(regexp = "^[A-Za-z0-9._-]+$", message = "Asset ID may only contain letters, numbers, '.', '_', and '-'")
        String id,

        @NotBlank(message = "Asset name is required")
        @Size(max = 120, message = "Asset name must be at most 120 characters")
        String name,

        @NotNull(message = "Asset type is required")
        AssetType assetType,

        @Size(max = 40, message = "Device type must be at most 40 characters")
        String deviceType,

        @NotNull(message = "Room ID is required")
        Long roomId
) {
}
