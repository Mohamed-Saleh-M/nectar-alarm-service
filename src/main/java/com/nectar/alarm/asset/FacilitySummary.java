package com.nectar.alarm.asset;

/**
 * Building-level summary tile payload for the facilities overview page.
 */
public record FacilitySummary(
        Long id,
        String name,
        int floorCount,
        int roomCount,
        int assetCount,
        long activeAlarms,
        long openWorkOrders,
        long inProgressWorkOrders
) {
}
