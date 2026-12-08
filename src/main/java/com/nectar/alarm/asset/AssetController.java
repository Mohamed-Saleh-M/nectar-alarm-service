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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.List;

/**
 * REST endpoints for inspecting registered Marina Tower assets and their UTC telemetry readings.
 */
@RestController
@RequestMapping("/assets")
@Tag(name = "Assets & Readings", description = "Building asset register and normalised UTC telemetry queries")
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @Operation(summary = "List registered assets (paginated, max 10 per page) with optional building and floor filters")
    @GetMapping
    public PagedResponse<AssetSummary> listAssets(
            @RequestParam(required = false) String building,
            @RequestParam(required = false) String floor,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size) {
        return assetService.listAssets(building, floor, page, size);
    }

    @Operation(summary = "Query UTC readings for an asset within an optional ISO-8601 time range")
    @GetMapping("/{id}/readings")
    public List<ReadingResponse> getReadings(
            @PathVariable String id,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        return assetService.getReadings(id, from, to);
    }

    @Operation(summary = "Get the latest reading per metric for an asset (ordered by reading timestamp)")
    @GetMapping("/{id}/latest")
    public List<ReadingResponse> getLatestReadings(@PathVariable String id) {
        return assetService.getLatestReadings(id);
    }

    @Operation(summary = "Register a new physical asset inside an existing floor room")
    @PostMapping
    public ResponseEntity<AssetSummary> createAsset(@Valid @RequestBody CreateAssetRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(assetService.createAsset(request));
    }

    @Operation(summary = "Rename an asset or relocate it to another room")
    @PatchMapping("/{id}")
    public AssetSummary updateAsset(
            @PathVariable String id,
            @Valid @RequestBody UpdateAssetRequest request) {
        return assetService.updateAsset(id, request);
    }

    @Operation(summary = "Delete an asset (requires force=true when readings, alarms, or work orders exist)")
    @DeleteMapping("/{id}")
    public ResponseEntity<Void> deleteAsset(
            @PathVariable String id,
            @RequestParam(defaultValue = "false") boolean force) {
        assetService.deleteAsset(id, force);
        return ResponseEntity.noContent().build();
    }
}
