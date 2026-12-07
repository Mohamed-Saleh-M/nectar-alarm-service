package com.nectar.alarm.asset;

import java.time.Instant;

/**
 * API view of a registered building asset including its Building / Floor / Room hierarchy.
 */
public record AssetSummary(
        String id,
        String name,
        AssetType assetType,
        String deviceType,
        String building,
        String floor,
        String room,
        String location,
        Instant installedAt
) {
    public static AssetSummary from(Asset asset) {
        Room room = asset.getRoom();
        Floor floor = room.getFloor();
        Building building = floor.getBuilding();
        return new AssetSummary(
                asset.getId(),
                asset.getName(),
                asset.getAssetType(),
                asset.getDeviceType(),
                building.getName(),
                floor.getName(),
                room.getName(),
                asset.getFullLocation(),
                asset.getInstalledAt());
    }
}
