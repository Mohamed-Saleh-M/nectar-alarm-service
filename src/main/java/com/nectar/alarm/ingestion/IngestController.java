package com.nectar.alarm.ingestion;

import com.nectar.alarm.ingestion.mqtt.MqttIngestionPublisher;
import com.nectar.alarm.ingestion.mqtt.MqttPublishResult;
import com.nectar.alarm.ingestion.mqtt.MqttStatusResponse;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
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
    private final MqttIngestionPublisher mqttIngestionPublisher;

    public IngestController(
            IngestionService ingestionService,
            MqttIngestionPublisher mqttIngestionPublisher) {
        this.ingestionService = ingestionService;
        this.mqttIngestionPublisher = mqttIngestionPublisher;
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

    @Operation(summary = "Check whether Mosquitto MQTT ingestion is enabled on the server")
    @GetMapping("/mqtt/status")
    public MqttStatusResponse mqttStatus() {
        return mqttIngestionPublisher.status();
    }

    @Operation(
            summary = "Publish raw device telemetry to Mosquitto MQTT",
            description = "Publishes a raw payload onto nectar/ingest/{deviceType} so Mosquitto delivers it to the MQTT subscriber.")
    @PostMapping(
            value = "/{deviceType}/mqtt",
            consumes = MediaType.ALL_VALUE,
            produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<MqttPublishResult> publishMqtt(
            @PathVariable String deviceType,
            @RequestBody(required = false) String rawPayload) {
        MqttPublishResult result = mqttIngestionPublisher.publish(deviceType, rawPayload);
        return ResponseEntity.accepted().body(result);
    }
}
