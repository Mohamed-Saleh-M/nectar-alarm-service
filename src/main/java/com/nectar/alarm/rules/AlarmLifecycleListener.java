package com.nectar.alarm.rules;

/**
 * Callback notified when an {@link Alarm} transitions to {@code ACTIVE} or {@code CLEARED}.
 */
public interface AlarmLifecycleListener {

    void onAlarmRaised(Alarm alarm);

    void onAlarmCleared(Alarm alarm);
}
