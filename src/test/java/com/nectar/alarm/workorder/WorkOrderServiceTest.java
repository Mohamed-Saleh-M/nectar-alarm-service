package com.nectar.alarm.workorder;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.asset.AssetType;
import com.nectar.alarm.asset.Building;
import com.nectar.alarm.asset.Floor;
import com.nectar.alarm.asset.Room;
import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.InvalidStateTransitionException;
import com.nectar.alarm.rules.Alarm;
import com.nectar.alarm.rules.AlarmPriority;
import com.nectar.alarm.rules.AlarmRule;
import com.nectar.alarm.rules.AlarmStatus;
import com.nectar.alarm.rules.RuleOperator;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class WorkOrderServiceTest {

    private static final Instant FIXED_NOW = Instant.parse("2026-12-08T12:00:00Z");

    @Mock
    private WorkOrderRepository workOrderRepository;
    @Mock
    private WorkOrderHistoryRepository historyRepository;
    @Mock
    private TechnicianRepository technicianRepository;

    private WorkOrderService service;
    private Asset fcuAsset;
    private Alarm alarm;
    private Technician ahmed;

    @BeforeEach
    void setUp() {
        service = new WorkOrderService(
                workOrderRepository,
                historyRepository,
                technicianRepository,
                Clock.fixed(FIXED_NOW, ZoneOffset.UTC));

        Building tower = new Building("Marina Tower");
        Floor floor2 = new Floor(tower, "Floor 2", 2);
        Room serverRoom = new Room(floor2, "Server Room");
        fcuAsset = new Asset("FCU-302", serverRoom, AssetType.FCU_CONTROLLER, "fcu", "FCU 302", FIXED_NOW);

        AlarmRule fcuRule = new AlarmRule(
                "FCU fault", "Fault code non-zero", "fault_code", null,
                RuleOperator.NEQ, 0.0, 0, AlarmPriority.HIGH, true);
        ReflectionTestUtils.setField(fcuRule, "id", 3L);

        alarm = new Alarm(fcuAsset, fcuRule, AlarmStatus.ACTIVE, AlarmPriority.HIGH, "FCU fault", FIXED_NOW, FIXED_NOW);
        ReflectionTestUtils.setField(alarm, "id", 100L);

        ahmed = new Technician("Ahmed (HVAC)", "HVAC");
        ReflectionTestUtils.setField(ahmed, "id", 1L);
    }

    @Test
    void createsAtMostOneWorkOrderPerAlarm() {
        WorkOrder existing = new WorkOrder(
                "FCU fault - FCU-302", "desc", WorkOrderType.CORRECTIVE, fcuAsset,
                fcuAsset.getFullLocation(), AlarmPriority.HIGH, alarm, FIXED_NOW);
        ReflectionTestUtils.setField(existing, "id", 50L);

        when(workOrderRepository.findByAlarmId(100L)).thenReturn(Optional.of(existing));

        WorkOrder result = service.createForAlarm(alarm);

        assertThat(result.getId()).isEqualTo(50L);
        verify(workOrderRepository, never()).saveAndFlush(any());
    }

    @Test
    void addsHistoryNoteWithoutClosingWhenAlarmClearsAndWorkOrderIsOpen() {
        alarm.clear(FIXED_NOW.plusSeconds(60));
        WorkOrder openWo = new WorkOrder(
                "FCU fault - FCU-302", "desc", WorkOrderType.CORRECTIVE, fcuAsset,
                fcuAsset.getFullLocation(), AlarmPriority.HIGH, alarm, FIXED_NOW);
        ReflectionTestUtils.setField(openWo, "id", 50L);

        when(workOrderRepository.findByAlarmId(100L)).thenReturn(Optional.of(openWo));

        service.recordAlarmCleared(alarm);

        assertThat(openWo.getStatus()).isEqualTo(WorkOrderStatus.OPEN);
        ArgumentCaptor<WorkOrderHistory> captor = ArgumentCaptor.forClass(WorkOrderHistory.class);
        verify(historyRepository).save(captor.capture());
        assertThat(captor.getValue().getEventType()).isEqualTo(WorkOrderEventType.ALARM_CLEARED_NOTE);
    }

    @Test
    void enforcesForwardOnlyLifecycleAndClosingNotes() {
        WorkOrder wo = new WorkOrder(
                "FCU fault - FCU-302", "desc", WorkOrderType.CORRECTIVE, fcuAsset,
                fcuAsset.getFullLocation(), AlarmPriority.HIGH, alarm, FIXED_NOW);
        ReflectionTestUtils.setField(wo, "id", 50L);

        when(workOrderRepository.findWithDetailsById(50L)).thenReturn(Optional.of(wo));
        when(technicianRepository.findById(1L)).thenReturn(Optional.of(ahmed));
        when(historyRepository.findByWorkOrderIdOrderByCreatedAtAscIdAsc(50L)).thenReturn(List.of());

        // Cannot jump from OPEN to IN_PROGRESS or CLOSED
        assertThatThrownBy(() -> service.start(50L)).isInstanceOf(InvalidStateTransitionException.class);
        assertThatThrownBy(() -> service.close(50L, "Done")).isInstanceOf(InvalidStateTransitionException.class);

        service.assign(50L, 1L);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.ASSIGNED);

        service.start(50L);
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.IN_PROGRESS);

        // Closing requires non-blank note
        assertThatThrownBy(() -> service.close(50L, "   ")).isInstanceOf(InvalidPayloadException.class);

        service.close(50L, "Replaced FCU fuse");
        assertThat(wo.getStatus()).isEqualTo(WorkOrderStatus.CLOSED);
        assertThat(wo.getClosingNotes()).isEqualTo("Replaced FCU fuse");

        // Closed work order cannot be reopened or reassigned
        assertThatThrownBy(() -> service.assign(50L, 1L)).isInstanceOf(InvalidStateTransitionException.class);
    }
}
