package com.nectar.alarm.workorder;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.PagedResponse;
import com.nectar.alarm.common.ResourceNotFoundException;
import com.nectar.alarm.rules.Alarm;
import com.nectar.alarm.rules.AlarmPriority;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Optional;

/**
 * Manages CMMS work order creation from alarms and enforces forward-only lifecycle transitions:
 * {@code OPEN -> ASSIGNED -> IN_PROGRESS -> CLOSED}.
 */
@Service
public class WorkOrderService {

    private static final Logger log = LoggerFactory.getLogger(WorkOrderService.class);
    private static final String SYSTEM_ACTOR = "system";

    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderHistoryRepository historyRepository;
    private final TechnicianRepository technicianRepository;
    private final Clock clock;

    public WorkOrderService(
            WorkOrderRepository workOrderRepository,
            WorkOrderHistoryRepository historyRepository,
            TechnicianRepository technicianRepository,
            Clock clock) {
        this.workOrderRepository = workOrderRepository;
        this.historyRepository = historyRepository;
        this.technicianRepository = technicianRepository;
        this.clock = clock;
    }

    @Transactional
    public WorkOrder createForAlarm(Alarm alarm) {
        Optional<WorkOrder> existing = workOrderRepository.findByAlarmId(alarm.getId());
        if (existing.isPresent()) {
            log.debug("Work order already exists for alarmId={}: workOrderId={}",
                    alarm.getId(), existing.get().getId());
            return existing.get();
        }

        Instant now = Instant.now(clock);
        String location = alarm.getAsset().getFullLocation();
        String title = alarm.getRule().getName() + " - " + alarm.getAsset().getId();
        String description = "Triggered by alarm #" + alarm.getId() + ": " + alarm.getMessage();

        WorkOrder workOrder = new WorkOrder(
                title,
                description,
                WorkOrderType.CORRECTIVE,
                alarm.getAsset(),
                location,
                alarm.getPriority(),
                alarm,
                now);

        WorkOrder saved;
        try {
            saved = workOrderRepository.saveAndFlush(workOrder);
        } catch (DataIntegrityViolationException ex) {
            return workOrderRepository.findByAlarmId(alarm.getId())
                    .orElseThrow(() -> ex);
        }

        recordHistory(
                saved,
                WorkOrderEventType.CREATED,
                "Work order created automatically from alarm #" + alarm.getId()
                        + " (" + alarm.getRule().getName() + ")",
                SYSTEM_ACTOR,
                now);

        log.info("Work order created: id={} priority={} asset={} alarmId={}",
                saved.getId(), saved.getPriority(), saved.getAsset().getId(), alarm.getId());
        return saved;
    }

    @Transactional
    public void recordAlarmCleared(Alarm alarm) {
        workOrderRepository.findByAlarmId(alarm.getId()).ifPresent(workOrder -> {
            if (workOrder.getStatus() == WorkOrderStatus.OPEN) {
                Instant now = Instant.now(clock);
                String note = "Linked alarm #" + alarm.getId()
                        + " cleared automatically at " + alarm.getClearedAt()
                        + "; work order remains Open for technician review.";
                recordHistory(workOrder, WorkOrderEventType.ALARM_CLEARED_NOTE, note, SYSTEM_ACTOR, now);
                log.info("Added auto-clear note to Open workOrderId={} for cleared alarmId={}",
                        workOrder.getId(), alarm.getId());
            }
        });
    }

    @Transactional
    public WorkOrderDetailResponse assign(Long workOrderId, Long technicianId) {
        WorkOrder workOrder = requireWorkOrder(workOrderId);
        Technician technician = technicianRepository.findById(technicianId)
                .orElseThrow(() -> new ResourceNotFoundException("Technician not found: " + technicianId));

        workOrder.assignTo(technician);
        workOrderRepository.save(workOrder);

        recordHistory(
                workOrder,
                WorkOrderEventType.ASSIGNED,
                "Assigned to technician " + technician.getName(),
                SYSTEM_ACTOR,
                Instant.now(clock));

        log.info("Work order assigned: id={} technician='{}'", workOrderId, technician.getName());
        return buildDetailResponse(workOrder);
    }

    @Transactional
    public WorkOrderDetailResponse start(Long workOrderId) {
        WorkOrder workOrder = requireWorkOrder(workOrderId);
        workOrder.start();
        workOrderRepository.save(workOrder);

        String actor = workOrder.getTechnician() != null ? workOrder.getTechnician().getName() : SYSTEM_ACTOR;
        recordHistory(
                workOrder,
                WorkOrderEventType.STARTED,
                "Work started by " + actor,
                actor,
                Instant.now(clock));

        log.info("Work order started: id={} status={}", workOrderId, workOrder.getStatus());
        return buildDetailResponse(workOrder);
    }

    @Transactional
    public WorkOrderDetailResponse close(Long workOrderId, String rawNotes) {
        if (rawNotes == null || rawNotes.isBlank()) {
            throw new InvalidPayloadException("Closing notes are required when closing a work order");
        }
        String trimmedNotes = rawNotes.trim();
        WorkOrder workOrder = requireWorkOrder(workOrderId);
        Instant now = Instant.now(clock);

        workOrder.close(trimmedNotes, now);
        workOrderRepository.save(workOrder);

        String actor = workOrder.getTechnician() != null ? workOrder.getTechnician().getName() : SYSTEM_ACTOR;
        recordHistory(
                workOrder,
                WorkOrderEventType.CLOSED,
                "Closed with notes: " + trimmedNotes,
                actor,
                now);

        log.info("Work order closed: id={} actor='{}'", workOrderId, actor);
        return buildDetailResponse(workOrder);
    }

    @Transactional(readOnly = true)
    public PagedResponse<WorkOrderSummaryResponse> listWorkOrders(
            String rawStatus,
            String rawPriority,
            String building,
            boolean excludeClosed,
            String rawSort,
            int page,
            int size) {
        WorkOrderStatus status = parseEnum(rawStatus, WorkOrderStatus.class, "work order status");
        AlarmPriority priority = parseEnum(rawPriority, AlarmPriority.class, "priority");
        String normalizedBuilding = (building == null || building.isBlank()) ? null : building.trim();
        String sortKey = parseSort(rawSort);

        Specification<WorkOrder> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (priority != null) {
                predicates.add(cb.equal(root.get("priority"), priority));
            }
            if (excludeClosed) {
                predicates.add(cb.notEqual(root.get("status"), WorkOrderStatus.CLOSED));
            }
            if (normalizedBuilding != null) {
                var buildingJoin = root.join("asset").join("room").join("floor").join("building");
                predicates.add(cb.equal(cb.lower(buildingJoin.get("name")), normalizedBuilding.toLowerCase(Locale.ROOT)));
            }
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                if ("priority".equals(sortKey)) {
                    var priorityRank = cb.<Integer>selectCase()
                            .when(cb.equal(root.get("priority"), AlarmPriority.CRITICAL), 4)
                            .when(cb.equal(root.get("priority"), AlarmPriority.HIGH), 3)
                            .when(cb.equal(root.get("priority"), AlarmPriority.MEDIUM), 2)
                            .otherwise(1);
                    query.orderBy(cb.desc(priorityRank), cb.desc(root.get("createdAt")), cb.desc(root.get("id")));
                } else {
                    query.orderBy(cb.desc(root.get("createdAt")), cb.desc(root.get("id")));
                }
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return PagedResponse.from(
                workOrderRepository.findAll(spec, PagedResponse.toPageable(page, size)),
                WorkOrderSummaryResponse::from);
    }

    private String parseSort(String rawSort) {
        if (rawSort == null || rawSort.isBlank()) {
            return "createdat";
        }
        String normalized = rawSort.trim().toLowerCase(Locale.ROOT);
        if (!"createdat".equals(normalized) && !"priority".equals(normalized)) {
            throw new InvalidPayloadException(
                    "Invalid work order sort '" + rawSort + "'. Expected one of: [createdAt, priority]");
        }
        return normalized;
    }

    @Transactional(readOnly = true)
    public WorkOrderDetailResponse getWorkOrderDetail(Long workOrderId) {
        WorkOrder workOrder = requireWorkOrder(workOrderId);
        return buildDetailResponse(workOrder);
    }

    @Transactional(readOnly = true)
    public List<TechnicianResponse> listTechnicians() {
        return technicianRepository.findAllByOrderByIdAsc().stream()
                .map(TechnicianResponse::from)
                .toList();
    }

    private WorkOrder requireWorkOrder(Long workOrderId) {
        return workOrderRepository.findWithDetailsById(workOrderId)
                .orElseThrow(() -> new ResourceNotFoundException("Work order not found: " + workOrderId));
    }

    private WorkOrderDetailResponse buildDetailResponse(WorkOrder workOrder) {
        List<WorkOrderHistory> history =
                historyRepository.findByWorkOrderIdOrderByCreatedAtAscIdAsc(workOrder.getId());
        return WorkOrderDetailResponse.from(workOrder, history);
    }

    private void recordHistory(
            WorkOrder workOrder,
            WorkOrderEventType eventType,
            String note,
            String actor,
            Instant createdAt) {
        historyRepository.save(new WorkOrderHistory(workOrder, eventType, note, actor, createdAt));
    }

    private <E extends Enum<E>> E parseEnum(String raw, Class<E> enumType, String label) {
        if (raw == null || raw.isBlank()) {
            return null;
        }
        String normalized = raw.trim().toUpperCase(Locale.ROOT);
        try {
            return Enum.valueOf(enumType, normalized);
        } catch (IllegalArgumentException ex) {
            throw new InvalidPayloadException(
                    "Invalid " + label + " '" + raw + "'. Expected one of: "
                            + Arrays.toString(enumType.getEnumConstants()));
        }
    }
}
