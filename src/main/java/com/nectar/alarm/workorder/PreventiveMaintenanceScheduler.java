package com.nectar.alarm.workorder;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.asset.AssetRepository;
import com.nectar.alarm.asset.AssetType;
import com.nectar.alarm.rules.AlarmPriority;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Periodically creates 90-day preventive maintenance work orders for every FCU asset,
 * independent of alarm conditions ({@code linkedAlarm = null}).
 */
@Component
@EnableConfigurationProperties(PreventiveMaintenanceProperties.class)
public class PreventiveMaintenanceScheduler {

    private static final Logger log = LoggerFactory.getLogger(PreventiveMaintenanceScheduler.class);
    private static final String SCHEDULER_ACTOR = "pm-scheduler";

    private final AssetRepository assetRepository;
    private final WorkOrderRepository workOrderRepository;
    private final WorkOrderHistoryRepository historyRepository;
    private final PreventiveMaintenanceProperties properties;
    private final Clock clock;

    public PreventiveMaintenanceScheduler(
            AssetRepository assetRepository,
            WorkOrderRepository workOrderRepository,
            WorkOrderHistoryRepository historyRepository,
            PreventiveMaintenanceProperties properties,
            Clock clock) {
        this.assetRepository = assetRepository;
        this.workOrderRepository = workOrderRepository;
        this.historyRepository = historyRepository;
        this.properties = properties;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.pm.cron:0 0 1 * * *}")
    @Transactional
    public List<WorkOrderSummaryResponse> generateDueWorkOrders() {
        int intervalDays = properties.effectiveIntervalDays();
        Instant now = Instant.now(clock);
        Instant cutoff = now.minus(Duration.ofDays(intervalDays));

        List<Asset> fcuAssets = assetRepository.findByAssetTypeOrderByIdAsc(AssetType.FCU_CONTROLLER);
        List<WorkOrderSummaryResponse> created = new ArrayList<>();

        for (Asset asset : fcuAssets) {
            if (!isMaintenanceDue(asset.getId(), cutoff)) {
                continue;
            }
            WorkOrder saved = createPreventiveWorkOrder(asset, intervalDays, now);
            created.add(WorkOrderSummaryResponse.from(saved));
        }

        if (!created.isEmpty()) {
            log.info("Preventive maintenance scan created {} work order(s) for FCU assets", created.size());
        } else {
            log.debug("Preventive maintenance scan completed: no FCU assets due (intervalDays={})", intervalDays);
        }
        return created;
    }

    private boolean isMaintenanceDue(String assetId, Instant cutoff) {
        Optional<WorkOrder> latestPm = workOrderRepository
                .findTopByAssetIdAndWorkOrderTypeOrderByCreatedAtDescIdDesc(assetId, WorkOrderType.PREVENTIVE);
        return latestPm.isEmpty() || !latestPm.get().getCreatedAt().isAfter(cutoff);
    }

    private WorkOrder createPreventiveWorkOrder(Asset asset, int intervalDays, Instant now) {
        String location = asset.getFullLocation();
        WorkOrder workOrder = new WorkOrder(
                intervalDays + "-Day Preventive Maintenance - " + asset.getId(),
                "Scheduled " + intervalDays + "-day preventive maintenance inspection for "
                        + asset.getName() + " (" + location + ").",
                WorkOrderType.PREVENTIVE,
                asset,
                location,
                AlarmPriority.MEDIUM,
                null,
                now);

        WorkOrder saved = workOrderRepository.save(workOrder);
        historyRepository.save(new WorkOrderHistory(
                saved,
                WorkOrderEventType.PREVENTIVE_CREATED,
                "Scheduled " + intervalDays + "-day preventive maintenance work order created",
                SCHEDULER_ACTOR,
                now));

        log.info("Preventive work order created: id={} asset={} location='{}'",
                saved.getId(), asset.getId(), location);
        return saved;
    }
}
