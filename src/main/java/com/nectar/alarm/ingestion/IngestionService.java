package com.nectar.alarm.ingestion;

import com.nectar.alarm.asset.Asset;
import com.nectar.alarm.asset.AssetRepository;
import com.nectar.alarm.asset.Reading;
import com.nectar.alarm.asset.ReadingRepository;
import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.ingestion.converter.ConverterRegistry;
import com.nectar.alarm.ingestion.converter.DeviceMessageConverter;
import com.nectar.alarm.ingestion.converter.StandardReading;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Core ingestion pipeline: resolves vendor converter, validates asset registration,
 * persists normalised UTC readings, and notifies registered {@link ReadingListener}s.
 */
@Service
public class IngestionService {

    private static final Logger log = LoggerFactory.getLogger(IngestionService.class);

    private final ConverterRegistry converterRegistry;
    private final AssetRepository assetRepository;
    private final ReadingRepository readingRepository;
    private final List<ReadingListener> readingListeners;
    private final Clock clock;

    public IngestionService(
            ConverterRegistry converterRegistry,
            AssetRepository assetRepository,
            ReadingRepository readingRepository,
            List<ReadingListener> readingListeners,
            Clock clock) {
        this.converterRegistry = converterRegistry;
        this.assetRepository = assetRepository;
        this.readingRepository = readingRepository;
        this.readingListeners = readingListeners;
        this.clock = clock;
    }

    @Transactional
    public IngestionResult ingest(String deviceType, String rawPayload) {
        log.info("Received message for deviceType={}", deviceType);

        List<StandardReading> standardReadings;
        DeviceMessageConverter converter;
        try {
            converter = converterRegistry.getRequiredConverter(deviceType);
            standardReadings = converter.convert(rawPayload);
        } catch (InvalidPayloadException ex) {
            log.warn("Rejected message for deviceType={}: {}", deviceType, ex.getMessage());
            throw ex;
        }

        if (standardReadings.isEmpty()) {
            log.warn("Rejected message for deviceType={}: converter returned zero readings", deviceType);
            throw new InvalidPayloadException("Converter produced no readings for payload");
        }

        Instant ingestedAt = Instant.now(clock);
        Map<String, Asset> resolvedAssets = resolveAndValidateAssets(standardReadings, converter.supportedDeviceType());

        List<Reading> savedReadings = new ArrayList<>(standardReadings.size());
        for (StandardReading sr : standardReadings) {
            Asset asset = resolvedAssets.get(sr.deviceId());
            Reading entity = new Reading(
                    asset,
                    sr.metric(),
                    sr.value(),
                    sr.unit(),
                    sr.timestamp(),
                    ingestedAt);
            savedReadings.add(entity);
        }
        // Flush before listener invocation so rule queries observe newly persisted readings.
        readingRepository.saveAllAndFlush(savedReadings);

        for (Reading saved : savedReadings) {
            for (ReadingListener listener : readingListeners) {
                listener.onReadingStored(saved.getAsset(), saved);
            }
        }

        String primaryDeviceId = standardReadings.getFirst().deviceId();
        log.info("Stored {} readings for deviceId={} deviceType={}",
                savedReadings.size(), primaryDeviceId, converter.supportedDeviceType());

        return new IngestionResult(primaryDeviceId, converter.supportedDeviceType(), ingestedAt, standardReadings);
    }

    private Map<String, Asset> resolveAndValidateAssets(
            List<StandardReading> readings,
            String expectedDeviceType) {
        Map<String, Asset> assetsById = new HashMap<>();
        for (StandardReading sr : readings) {
            if (assetsById.containsKey(sr.deviceId())) {
                continue;
            }
            Asset asset = assetRepository.findWithLocationById(sr.deviceId())
                    .orElseThrow(() -> {
                        log.warn("Rejected message for deviceType={}: unknown deviceId={}",
                                expectedDeviceType, sr.deviceId());
                        return new InvalidPayloadException("Unknown or unregistered device: " + sr.deviceId());
                    });
            if (!expectedDeviceType.equalsIgnoreCase(asset.getDeviceType())) {
                log.warn("Rejected message for deviceId={}: registered as deviceType={}, received {}",
                        sr.deviceId(), asset.getDeviceType(), expectedDeviceType);
                throw new InvalidPayloadException(
                        "Device '" + sr.deviceId() + "' is registered as '" + asset.getDeviceType()
                                + "', not '" + expectedDeviceType + "'");
            }
            assetsById.put(sr.deviceId(), asset);
        }
        return assetsById;
    }
}
