package com.nectar.alarm.workorder;

import com.nectar.alarm.rules.Alarm;
import com.nectar.alarm.rules.AlarmLifecycleListener;
import org.springframework.stereotype.Component;

/**
 * Bridges {@link com.nectar.alarm.rules.RulesEngineService} lifecycle events to CMMS work orders.
 */
@Component
public class WorkOrderAlarmListener implements AlarmLifecycleListener {

    private final WorkOrderService workOrderService;

    public WorkOrderAlarmListener(WorkOrderService workOrderService) {
        this.workOrderService = workOrderService;
    }

    @Override
    public void onAlarmRaised(Alarm alarm) {
        workOrderService.createForAlarm(alarm);
    }

    @Override
    public void onAlarmCleared(Alarm alarm) {
        workOrderService.recordAlarmCleared(alarm);
    }
}
