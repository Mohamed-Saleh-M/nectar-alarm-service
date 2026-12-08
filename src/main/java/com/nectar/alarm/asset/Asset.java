package com.nectar.alarm.asset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Registered physical device or equipment tracked in a building room.
 */
@Entity
@Table(name = "assets")
public class Asset {

    @Id
    @Column(length = 64)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "room_id", nullable = false)
    private Room room;

    @Enumerated(EnumType.STRING)
    @Column(name = "asset_type", nullable = false, length = 40)
    private AssetType assetType;

    @Column(name = "device_type", nullable = false, length = 40)
    private String deviceType;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "installed_at", nullable = false)
    private Instant installedAt;

    protected Asset() {
    }

    public Asset(String id, Room room, AssetType assetType, String deviceType, String name, Instant installedAt) {
        this.id = id;
        this.room = room;
        this.assetType = assetType;
        this.deviceType = deviceType;
        this.name = name;
        this.installedAt = installedAt;
    }

    public String getId() {
        return id;
    }

    public Room getRoom() {
        return room;
    }

    public AssetType getAssetType() {
        return assetType;
    }

    public String getDeviceType() {
        return deviceType;
    }

    public String getName() {
        return name;
    }

    public Instant getInstalledAt() {
        return installedAt;
    }

    public void update(String name, Room room) {
        this.name = name;
        this.room = room;
    }

    /**
     * Formats the asset location as "Building / Floor / Room".
     */
    public String getFullLocation() {
        Floor floor = room.getFloor();
        Building building = floor.getBuilding();
        return building.getName() + " / " + floor.getName() + " / " + room.getName();
    }
}
