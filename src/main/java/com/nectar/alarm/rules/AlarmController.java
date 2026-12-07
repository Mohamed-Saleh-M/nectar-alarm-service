package com.nectar.alarm.rules;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for querying raised/cleared alarms and inspecting data-driven alarm rules.
 */
@RestController
@Tag(name = "Alarms & Rules", description = "Active/cleared alarm monitoring and configured rule definitions")
public class AlarmController {

    private final AlarmQueryService alarmQueryService;

    public AlarmController(AlarmQueryService alarmQueryService) {
        this.alarmQueryService = alarmQueryService;
    }

    @Operation(summary = "List alarms optionally filtered by status (ACTIVE or CLEARED)")
    @GetMapping("/alarms")
    public List<AlarmResponse> listAlarms(@RequestParam(required = false) String status) {
        return alarmQueryService.listAlarms(status);
    }

    @Operation(summary = "List configured data-driven alarm rules")
    @GetMapping("/rules")
    public List<AlarmRuleResponse> listRules() {
        return alarmQueryService.listRules();
    }
}
