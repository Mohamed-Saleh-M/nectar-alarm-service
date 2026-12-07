package com.nectar.alarm.rules;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for querying raised/cleared alarms and inspecting data-driven alarm rules.
 */
@RestController
public class AlarmController {

    private final AlarmQueryService alarmQueryService;

    public AlarmController(AlarmQueryService alarmQueryService) {
        this.alarmQueryService = alarmQueryService;
    }

    @GetMapping("/alarms")
    public List<AlarmResponse> listAlarms(@RequestParam(required = false) String status) {
        return alarmQueryService.listAlarms(status);
    }

    @GetMapping("/rules")
    public List<AlarmRuleResponse> listRules() {
        return alarmQueryService.listRules();
    }
}
