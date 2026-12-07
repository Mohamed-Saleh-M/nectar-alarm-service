package com.nectar.alarm.asset;

import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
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
public class AssetController {

    private final AssetService assetService;

    public AssetController(AssetService assetService) {
        this.assetService = assetService;
    }

    @GetMapping
    public List<AssetSummary> listAssets() {
        return assetService.listAssets();
    }

    @GetMapping("/{id}/readings")
    public List<ReadingResponse> getReadings(
            @PathVariable String id,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to) {
        return assetService.getReadings(id, from, to);
    }

    @GetMapping("/{id}/latest")
    public List<ReadingResponse> getLatestReadings(@PathVariable String id) {
        return assetService.getLatestReadings(id);
    }
}
