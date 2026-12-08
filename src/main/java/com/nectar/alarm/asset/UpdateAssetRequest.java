package com.nectar.alarm.asset;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/**
 * Request payload to rename an asset and/or relocate it to another room.
 */
public record UpdateAssetRequest(
        @NotBlank(message = "Asset name is required")
        @Size(max = 120, message = "Asset name must be at most 120 characters")
        String name,

        Long roomId
) {
}
