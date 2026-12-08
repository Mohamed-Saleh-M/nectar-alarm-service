package com.nectar.alarm.asset;

/**
 * Physical category of a monitored building asset and its default ingestion {@code deviceType} slug.
 */
public enum AssetType {
    TEMPERATURE_SENSOR("temperature"),
    WATER_LEAK_SENSOR("water-leak"),
    FCU_CONTROLLER("fcu");

    private final String defaultDeviceType;

    AssetType(String defaultDeviceType) {
        this.defaultDeviceType = defaultDeviceType;
    }

    public String defaultDeviceType() {
        return defaultDeviceType;
    }
}
