package com.nectar.alarm.workorder;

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
import jakarta.persistence.Table;

import java.time.Instant;

/**
 * Immutable audit entry recording a lifecycle event or system note on a {@link WorkOrder}.
 */
@Entity
@Table(name = "work_order_history")
public class WorkOrderHistory {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "work_order_id", nullable = false)
    private WorkOrder workOrder;

    @Enumerated(EnumType.STRING)
    @Column(name = "event_type", nullable = false, length = 40)
    private WorkOrderEventType eventType;

    @Column(nullable = false, length = 1000)
    private String note;

    @Column(nullable = false, length = 120)
    private String actor;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt;

    protected WorkOrderHistory() {
    }

    public WorkOrderHistory(
            WorkOrder workOrder,
            WorkOrderEventType eventType,
            String note,
            String actor,
            Instant createdAt) {
        this.workOrder = workOrder;
        this.eventType = eventType;
        this.note = note;
        this.actor = actor;
        this.createdAt = createdAt;
    }

    public Long getId() {
        return id;
    }

    public WorkOrder getWorkOrder() {
        return workOrder;
    }

    public WorkOrderEventType getEventType() {
        return eventType;
    }

    public String getNote() {
        return note;
    }

    public String getActor() {
        return actor;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }
}
