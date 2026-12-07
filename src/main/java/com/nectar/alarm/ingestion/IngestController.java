package com.nectar.alarm.ingestion;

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
public class IngestController {

    private final IngestionService ingestionService;

    public IngestController(IngestionService ingestionService) {
        this.ingestionService = ingestionService;
    }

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
