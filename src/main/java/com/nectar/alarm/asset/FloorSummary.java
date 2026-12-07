package com.nectar.alarm.asset;

/**
 * Floor-level summary row returned by the paginated {@code GET /floors} endpoint.
 */
public record FloorSummary(
        Long id,
        String name,
        int floorNumber,
        String building,
        int roomCount,
        int assetCount
) {
}
