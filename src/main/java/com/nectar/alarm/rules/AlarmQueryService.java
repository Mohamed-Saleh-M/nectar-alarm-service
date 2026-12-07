package com.nectar.alarm.rules;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.PagedResponse;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Arrays;
import java.util.List;
import java.util.Locale;

/**
 * Read-side queries for alarms and configured alarm rules.
 */
@Service
@Transactional(readOnly = true)
public class AlarmQueryService {

    private final AlarmRepository alarmRepository;
    private final AlarmRuleRepository alarmRuleRepository;

    public AlarmQueryService(
            AlarmRepository alarmRepository,
            AlarmRuleRepository alarmRuleRepository) {
        this.alarmRepository = alarmRepository;
        this.alarmRuleRepository = alarmRuleRepository;
    }

    public PagedResponse<AlarmResponse> listAlarms(String rawStatus, String building, int page, int size) {
        AlarmStatus status = (rawStatus == null || rawStatus.isBlank()) ? null : parseStatus(rawStatus);
        String normalizedBuilding = (building == null || building.isBlank()) ? null : building.trim();

        return PagedResponse.from(
                alarmRepository.findFiltered(status, normalizedBuilding, PagedResponse.toPageable(page, size)),
                AlarmResponse::from);
    }

    public List<AlarmRuleResponse> listRules() {
        return alarmRuleRepository.findAllByOrderByIdAsc().stream()
                .map(AlarmRuleResponse::from)
                .toList();
    }

    private AlarmStatus parseStatus(String rawStatus) {
        String normalized = rawStatus.trim().toUpperCase(Locale.ROOT);
        try {
            return AlarmStatus.valueOf(normalized);
        } catch (IllegalArgumentException ex) {
            throw new InvalidPayloadException(
                    "Invalid alarm status '" + rawStatus + "'. Expected one of: "
                            + Arrays.toString(AlarmStatus.values()));
        }
    }
}
