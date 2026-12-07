package com.nectar.alarm.asset;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoint exposing facility tiles with live alarm and work order summary counts.
 */
@RestController
@RequestMapping("/buildings")
@Tag(name = "Facilities", description = "Building overview with live alarm and work order indicators")
public class FacilityController {

    private final FacilityService facilityService;

    public FacilityController(FacilityService facilityService) {
        this.facilityService = facilityService;
    }

    @Operation(summary = "List facilities with floor/room/asset counts and active alarm/work-order badges")
    @GetMapping
    public List<FacilitySummary> listFacilities() {
        return facilityService.listFacilities();
    }
}
