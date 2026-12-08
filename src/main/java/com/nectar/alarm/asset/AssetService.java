package com.nectar.alarm.asset;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.PagedResponse;
import com.nectar.alarm.common.ResourceNotFoundException;
import jakarta.persistence.criteria.Predicate;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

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

    public PagedResponse<AssetSummary> listAssets(String buildingName, String floorName, int page, int size) {
        String normalizedBuilding = normalizeFilter(buildingName);
        String normalizedFloor = normalizeFilter(floorName);

        // Build criteria dynamically so PostgreSQL never receives untyped null parameters in LOWER().
        Specification<Asset> spec = (root, query, cb) -> {
            var roomJoin = root.join("room");
            var floorJoin = roomJoin.join("floor");
            var buildingJoin = floorJoin.join("building");
            List<Predicate> predicates = new ArrayList<>();
            if (normalizedBuilding != null) {
                predicates.add(cb.equal(cb.lower(buildingJoin.get("name")), normalizedBuilding.toLowerCase(Locale.ROOT)));
            }
            if (normalizedFloor != null) {
                predicates.add(cb.equal(cb.lower(floorJoin.get("name")), normalizedFloor.toLowerCase(Locale.ROOT)));
            }
            if (Long.class != query.getResultType() && long.class != query.getResultType()) {
                query.orderBy(
                        cb.asc(floorJoin.get("floorNumber")),
                        cb.asc(roomJoin.get("name")),
                        cb.asc(root.get("id")));
            }
            return cb.and(predicates.toArray(Predicate[]::new));
        };

        return PagedResponse.from(
                assetRepository.findAll(spec, PagedResponse.toPageable(page, size)),
                AssetSummary::from);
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

    private String normalizeFilter(String value) {
        return (value == null || value.isBlank()) ? null : value.trim();
    }
}
