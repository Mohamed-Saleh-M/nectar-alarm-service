package com.nectar.alarm.workorder;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.common.InvalidStateTransitionException;
import com.nectar.alarm.rules.Alarm;
import com.nectar.alarm.rules.AlarmPriority;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * CMMS maintenance work order linked to an {@link Asset} and optionally an {@link Alarm}.
 */
@Entity
@Table(name = "work_orders")
public class WorkOrder {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(nullable = false, length = 1000)
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_order_type", nullable = false, length = 24)
    private WorkOrderType workOrderType;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "asset_id", nullable = false)
    private Asset asset;

    @Column(nullable = false, length = 255)
    private String location;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 16)
    private AlarmPriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 24)
    private WorkOrderStatus status;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "technician_id")
    private Technician technician;

    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "alarm_id", unique = true)
    private Alarm alarm;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    @Column(name = "closed_at")
    private Instant closedAt;

    @Column(name = "closing_notes", length = 1000)
    private String closingNotes;

    protected WorkOrder() {
    }

    public WorkOrder(
            String title,
            String description,
            WorkOrderType workOrderType,
            Asset asset,
            String location,
            AlarmPriority priority,
            Alarm alarm,
            Instant createdAt) {
        this.title = title;
        this.description = description;
        this.workOrderType = workOrderType;
        this.asset = asset;
        this.location = location;
        this.priority = priority;
        this.status = WorkOrderStatus.OPEN;
        this.alarm = alarm;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public String getDescription() {
        return description;
    }

    public WorkOrderType getWorkOrderType() {
        return workOrderType;
    }

    public Asset getAsset() {
        return asset;
    }

    public String getLocation() {
        return location;
    }

    public AlarmPriority getPriority() {
        return priority;
    }

    public WorkOrderStatus getStatus() {
        return status;
    }

    public Technician getTechnician() {
        return technician;
    }

    public Alarm getAlarm() {
        return alarm;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public Instant getClosedAt() {
        return closedAt;
    }

    public String getClosingNotes() {
        return closingNotes;
    }

    public void assignTo(Technician technician) {
        requireStatus(WorkOrderStatus.OPEN, "assign");
        this.technician = technician;
        this.status = WorkOrderStatus.ASSIGNED;
    }

    public void start() {
        requireStatus(WorkOrderStatus.ASSIGNED, "start");
        this.status = WorkOrderStatus.IN_PROGRESS;
    }

    public void close(String notes, Instant closedAt) {
        requireStatus(WorkOrderStatus.IN_PROGRESS, "close");
        this.status = WorkOrderStatus.CLOSED;
        this.closingNotes = notes;
        this.closedAt = closedAt;
    }

    private void requireStatus(WorkOrderStatus expected, String action) {
        if (this.status != expected) {
            throw new InvalidStateTransitionException(
                    "Cannot " + action + " work order " + id + " in status " + this.status
                            + "; expected " + expected);
        }
    }
}
