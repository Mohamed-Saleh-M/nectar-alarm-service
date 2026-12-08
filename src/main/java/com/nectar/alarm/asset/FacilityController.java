package com.nectar.alarm.asset;

import com.nectar.alarm.common.PagedResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * REST endpoints exposing facility, floor, and room hierarchy management.
 */
@RestController
@Tag(name = "Facilities", description = "Building, floor, and room hierarchy management")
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

    @Operation(summary = "Create a new facility (building)")
    @PostMapping("/buildings")
    public ResponseEntity<FacilitySummary> createBuilding(@Valid @RequestBody CreateBuildingRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(facilityService.createBuilding(request));
    }

    @Operation(summary = "Rename an existing facility (building)")
    @PatchMapping("/buildings/{buildingId}")
    public FacilitySummary updateBuilding(
            @PathVariable Long buildingId,
            @Valid @RequestBody UpdateBuildingRequest request) {
        return facilityService.updateBuilding(buildingId, request);
    }

    @Operation(summary = "Delete a facility (requires force=true when facility contains floors or assets)")
    @DeleteMapping("/buildings/{buildingId}")
    public ResponseEntity<Void> deleteBuilding(
            @PathVariable Long buildingId,
            @RequestParam(defaultValue = "false") boolean force) {
        facilityService.deleteBuilding(buildingId, force);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "List floors with room and asset counts (paginated, max 10 per page)")
    @GetMapping("/floors")
    public PagedResponse<FloorSummary> listFloors(
            @RequestParam(required = false) String building,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return facilityService.listFloors(building, page, size);
    }

    @Operation(summary = "Create a new floor (with optional initial rooms) inside a building")
    @PostMapping("/floors")
    public ResponseEntity<FloorSummary> createFloor(@Valid @RequestBody CreateFloorRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(facilityService.createFloor(request));
    }

    @Operation(summary = "List rooms on a floor with asset counts")
    @GetMapping("/floors/{floorId}/rooms")
    public List<RoomSummary> listFloorRooms(@PathVariable Long floorId) {
        return facilityService.listFloorRooms(floorId);
    }

    @Operation(summary = "Create a new room inside an existing floor")
    @PostMapping("/floors/{floorId}/rooms")
    public ResponseEntity<RoomSummary> createRoom(
            @PathVariable Long floorId,
            @Valid @RequestBody CreateRoomRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(facilityService.createRoom(floorId, request));
    }

    @Operation(summary = "Rename a floor or update its floor number")
    @PatchMapping("/floors/{floorId}")
    public FloorSummary updateFloor(
            @PathVariable Long floorId,
            @Valid @RequestBody UpdateFloorRequest request) {
        return facilityService.updateFloor(floorId, request);
    }

    @Operation(summary = "Delete a floor (requires force=true when rooms contain assets)")
    @DeleteMapping("/floors/{floorId}")
    public ResponseEntity<Void> deleteFloor(
            @PathVariable Long floorId,
            @RequestParam(defaultValue = "false") boolean force) {
        facilityService.deleteFloor(floorId, force);
        return ResponseEntity.noContent().build();
    }

    @Operation(summary = "Rename a room on an existing floor")
    @PatchMapping("/floors/{floorId}/rooms/{roomId}")
    public RoomSummary updateRoom(
            @PathVariable Long floorId,
            @PathVariable Long roomId,
            @Valid @RequestBody UpdateRoomRequest request) {
        return facilityService.updateRoom(floorId, roomId, request);
    }

    @Operation(summary = "Delete a room (requires force=true when room contains assets)")
    @DeleteMapping("/floors/{floorId}/rooms/{roomId}")
    public ResponseEntity<Void> deleteRoom(
            @PathVariable Long floorId,
            @PathVariable Long roomId,
            @RequestParam(defaultValue = "false") boolean force) {
        facilityService.deleteRoom(floorId, roomId, force);
        return ResponseEntity.noContent().build();
    }
}
