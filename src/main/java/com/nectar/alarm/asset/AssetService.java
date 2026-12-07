package com.nectar.alarm.asset;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.ResourceNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.List;

/**
 * Read-side queries for building assets and their normalised UTC telemetry readings.
 */
@Service
@Transactional(readOnly = true)
public class AssetService {

    private final AssetRepository assetRepository;
    private final ReadingRepository readingRepository;
    private final Clock clock;

    public AssetService(
            AssetRepository assetRepository,
            ReadingRepository readingRepository,
            Clock clock) {
        this.assetRepository = assetRepository;
        this.readingRepository = readingRepository;
        this.clock = clock;
    }

    public List<AssetSummary> listAssets(String buildingName) {
        return assetRepository.findAllByOrderByIdAsc().stream()
                .map(AssetSummary::from)
                .filter(summary -> buildingName == null
                        || buildingName.isBlank()
                        || summary.building().equalsIgnoreCase(buildingName.trim()))
                .toList();
    }

    public List<ReadingResponse> getReadings(String assetId, Instant from, Instant to) {
        requireAssetExists(assetId);
        if (from != null && to != null && from.isAfter(to)) {
            throw new InvalidPayloadException("Query parameter 'from' must not be after 'to'");
        }
        Instant effectiveFrom = from != null ? from : Instant.EPOCH;
        Instant effectiveTo = to != null ? to : Instant.now(clock);

        return readingRepository
                .findByAssetIdAndReadingTimestampBetweenOrderByReadingTimestampAscIdAsc(
                        assetId, effectiveFrom, effectiveTo)
                .stream()
                .map(ReadingResponse::from)
                .toList();
    }

    public List<ReadingResponse> getLatestReadings(String assetId) {
        requireAssetExists(assetId);
        return readingRepository.findLatestPerMetric(assetId).stream()
                .map(ReadingResponse::from)
                .toList();
    }

    private void requireAssetExists(String assetId) {
        if (!assetRepository.existsById(assetId)) {
            throw new ResourceNotFoundException("Asset not found: " + assetId);
        }
    }
}
