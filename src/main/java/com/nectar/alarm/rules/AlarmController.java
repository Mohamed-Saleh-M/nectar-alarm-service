package com.nectar.alarm.rules;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints for querying raised/cleared alarms and managing data-driven alarm rules.
 */
@RestController
@Tag(name = "Alarms & Rules", description = "Active/cleared alarm monitoring and configurable rule definitions")
public class AlarmController {

    private final AlarmQueryService alarmQueryService;
    private final AlarmRuleService alarmRuleService;

    public AlarmController(
            AlarmQueryService alarmQueryService,
            AlarmRuleService alarmRuleService) {
        this.alarmQueryService = alarmQueryService;
        this.alarmRuleService = alarmRuleService;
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

    @Operation(summary = "Create a new data-driven alarm rule")
    @PostMapping("/rules")
    public ResponseEntity<AlarmRuleResponse> createRule(@Valid @RequestBody CreateAlarmRuleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(alarmRuleService.createRule(request));
    }

    @Operation(summary = "Update an existing alarm rule threshold, duration, priority, or enabled flag")
    @PatchMapping("/rules/{id}")
    public AlarmRuleResponse updateRule(
            @PathVariable Long id,
            @Valid @RequestBody UpdateAlarmRuleRequest request) {
        return alarmRuleService.updateRule(id, request);
    }
}
