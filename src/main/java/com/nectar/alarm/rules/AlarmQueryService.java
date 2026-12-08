package com.nectar.alarm.rules;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.PagedResponse;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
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

        Specification<Alarm> spec = (root, query, cb) -> {
            List<Predicate> predicates = new ArrayList<>();
            if (status != null) {
                predicates.add(cb.equal(root.get("status"), status));
            }
            if (normalizedBuilding != null) {
                var buildingJoin = root.join("asset").join("room").join("floor").join("building");
                predicates.add(cb.equal(cb.lower(buildingJoin.get("name")), normalizedBuilding.toLowerCase(Locale.ROOT)));
            }
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                query.orderBy(cb.desc(root.get("raisedAt")), cb.desc(root.get("id")));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return PagedResponse.from(
                alarmRepository.findAll(spec, PagedResponse.toPageable(page, size)),
                AlarmResponse::from);
    }

    public PagedResponse<AlarmRuleResponse> listRules(int page, int size) {
        return PagedResponse.from(
                alarmRuleRepository.findAllByOrderByIdAsc(PagedResponse.toPageable(page, size)),
                AlarmRuleResponse::from);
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
