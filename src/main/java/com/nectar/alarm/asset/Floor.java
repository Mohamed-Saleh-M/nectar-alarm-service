package com.nectar.alarm.asset;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

/**
 * Floor belonging to a {@link Building}.
 */
@Entity
@Table(name = "floors")
public class Floor {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "building_id", nullable = false)
    private Building building;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(name = "floor_number", nullable = false)
    private int floorNumber;

    protected Floor() {
    }

    public Floor(Building building, String name, int floorNumber) {
        this.building = building;
        this.name = name;
        this.floorNumber = floorNumber;
    }

    public Long getId() {
        return id;
    }

    public Building getBuilding() {
        return building;
    }

    public String getName() {
        return name;
    }

    public int getFloorNumber() {
        return floorNumber;
    }

    public void update(String name, int floorNumber) {
        this.name = name;
        this.floorNumber = floorNumber;
    }
}
