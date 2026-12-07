package com.nectar.alarm.workorder;

import com.nectar.alarm.rules.AlarmPriority;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long> {

    Optional<WorkOrder> findByAlarmId(Long alarmId);

    Optional<WorkOrder> findTopByAssetIdAndWorkOrderTypeOrderByCreatedAtDescIdDesc(
            String assetId,
            WorkOrderType workOrderType);

    @EntityGraph(attributePaths = {"asset", "technician", "alarm"})
    Optional<WorkOrder> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"asset", "technician", "alarm"})
    @Query("""
            SELECT w FROM WorkOrder w
            WHERE (:status IS NULL OR w.status = :status)
              AND (:priority IS NULL OR w.priority = :priority)
            ORDER BY w.createdAt DESC, w.id DESC
            """)
    List<WorkOrder> findFiltered(
            @Param("status") WorkOrderStatus status,
            @Param("priority") AlarmPriority priority);
}
