package com.nectar.alarm.ingestion;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * HTTP ingestion endpoint accepting heterogeneous vendor payloads and normalising them to UTC readings.
 */
@RestController
@RequestMapping("/ingest")
@Tag(name = "Ingestion", description = "Device telemetry ingestion and vendor payload normalisation")
public class IngestController {

    private final IngestionService ingestionService;

    public IngestController(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

    @Operation(
            summary = "Ingest raw device telemetry",
            description = "Accepts raw JSON or plain-text payloads for temperature, water-leak, or fcu devices.")
    @PostMapping(
            value = "/{deviceType}",
            consumes = MediaType.ALL_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<IngestionResult> ingest(
            @PathVariable String deviceType,
            @RequestBody(required = false) String rawPayload) {
        IngestionResult result = ingestionService.ingest(deviceType, rawPayload);
        return ResponseEntity.status(HttpStatus.CREATED).body(result);
    }
}
