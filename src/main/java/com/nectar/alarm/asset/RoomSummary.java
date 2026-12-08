package com.nectar.alarm.asset;

/**
 * Room-level summary returned for a floor, including rooms with zero assets.
 */
public record RoomSummary(
        Long id,
        String name,
        int assetCount
) {
}
