package com.nectar.alarm.workorder;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface WorkOrderRepository extends JpaRepository<WorkOrder, Long>, JpaSpecificationExecutor<WorkOrder> {

    Optional<WorkOrder> findByAlarmId(Long alarmId);

    Optional<WorkOrder> findTopByAssetIdAndWorkOrderTypeOrderByCreatedAtDescIdDesc(
            String assetId,
            WorkOrderType workOrderType);

    @EntityGraph(attributePaths = {"asset", "technician", "alarm"})
    Optional<WorkOrder> findWithDetailsById(Long id);

    @EntityGraph(attributePaths = {"asset", "technician", "alarm"})
    List<WorkOrder> findAllByOrderByCreatedAtDescIdDesc();

    @Override
    @EntityGraph(attributePaths = {"asset", "technician", "alarm"})
    Page<WorkOrder> findAll(Specification<WorkOrder> spec, Pageable pageable);
}
