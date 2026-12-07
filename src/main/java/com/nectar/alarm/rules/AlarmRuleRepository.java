package com.nectar.alarm.rules;

import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AlarmRuleRepository extends JpaRepository<AlarmRule, Long> {

    List<AlarmRule> findByMetricAndEnabledTrueOrderByIdAsc(String metric);

    List<AlarmRule> findAllByOrderByIdAsc();
}
