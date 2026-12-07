package com.nectar.alarm.workorder;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.asset.AssetRepository;
import com.nectar.alarm.asset.AssetType;
import com.nectar.alarm.asset.Building;
import com.nectar.alarm.asset.Floor;
import com.nectar.alarm.asset.Room;
import com.nectar.alarm.rules.AlarmPriority;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PreventiveMaintenanceSchedulerTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-08T01:00:00Z");

    @Mock
    private AssetRepository assetRepository;
    @Mock
    private WorkOrderRepository workOrderRepository;
    @Mock
    private WorkOrderHistoryRepository historyRepository;

    private PreventiveMaintenanceScheduler scheduler;
    private Asset fcu301;
    private Asset fcu302;

    @BeforeEach
    void setUp() {
        scheduler = new PreventiveMaintenanceScheduler(
                assetRepository,
                workOrderRepository,
                historyRepository,
                new PreventiveMaintenanceProperties("0 0 1 * * *", 90),
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC));

        Building tower = new Building("Marina Tower");
        Floor floor2 = new Floor(tower, "Floor 2", 2);
        Room office = new Room(floor2, "Office 201");
        Room server = new Room(floor2, "Server Room");
        fcu301 = new Asset("FCU-301", office, AssetType.FCU_CONTROLLER, "fcu", "FCU 301", FIXED_NOW);
        fcu302 = new Asset("FCU-302", server, AssetType.FCU_CONTROLLER, "fcu", "FCU 302", FIXED_NOW);
    }

    @Test
    void createsPreventiveWorkOrderWhenDueAndSkipsRecentOnes() {
        WorkOrder recentPm = new WorkOrder(
                "90-Day Preventive Maintenance - FCU-301", "desc", WorkOrderType.PREVENTIVE,
                fcu301, fcu301.getFullLocation(), AlarmPriority.MEDIUM, null,
                FIXED_NOW.minus(Duration.ofDays(30)));
        ReflectionTestUtils.setField(recentPm, "id", 1L);

        WorkOrder expiredPm = new WorkOrder(
                "90-Day Preventive Maintenance - FCU-302", "desc", WorkOrderType.PREVENTIVE,
                fcu302, fcu302.getFullLocation(), AlarmPriority.MEDIUM, null,
                FIXED_NOW.minus(Duration.ofDays(91)));
        ReflectionTestUtils.setField(expiredPm, "id", 2L);

        when(assetRepository.findByAssetTypeOrderByIdAsc(AssetType.FCU_CONTROLLER))
                .thenReturn(List.of(fcu301, fcu302));
        when(workOrderRepository.findTopByAssetIdAndWorkOrderTypeOrderByCreatedAtDescIdDesc("FCU-301", WorkOrderType.PREVENTIVE))
                .thenReturn(Optional.of(recentPm));
        when(workOrderRepository.findTopByAssetIdAndWorkOrderTypeOrderByCreatedAtDescIdDesc("FCU-302", WorkOrderType.PREVENTIVE))
                .thenReturn(Optional.of(expiredPm));
        when(workOrderRepository.save(any(WorkOrder.class))).thenAnswer(inv -> {
            WorkOrder wo = inv.getArgument(0);
            ReflectionTestUtils.setField(wo, "id", 99L);
            return wo;
        });

        List<WorkOrderSummaryResponse> created = scheduler.generateDueWorkOrders();

        assertThat(created).hasSize(1);
        assertThat(created.getFirst().assetId()).isEqualTo("FCU-302");
        assertThat(created.getFirst().workOrderType()).isEqualTo(WorkOrderType.PREVENTIVE);
        assertThat(created.getFirst().linkedAlarmId()).isNull();
    }
}
