package com.nectar.alarm.asset;

import com.nectar.alarm.common.PagedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints exposing facility and floor summaries.
 */
@RestController
@Tag(name = "Facilities", description = "Building and floor hierarchy overview")
public class FacilityController {

    private final FacilityService facilityService;

    public FacilityController(FacilityService facilityService) {
        this.facilityService = facilityService;
    }

    @Operation(summary = "List facilities with floor/room/asset counts and active alarm/work-order counts")
    @GetMapping("/buildings")
    public List<FacilitySummary> listFacilities() {
        return facilityService.listFacilities();
    }

    @Operation(summary = "List floors with room and asset counts (paginated, max 10 per page)")
    @GetMapping("/floors")
    public PagedResponse<FloorSummary> listFloors(
            @RequestParam(required = false) String building,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return facilityService.listFloors(building, page, size);
    }
}
