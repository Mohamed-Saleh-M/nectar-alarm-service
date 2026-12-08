package com.nectar.alarm.asset;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.InvalidStateTransitionException;
import com.nectar.alarm.common.PagedResponse;
import com.nectar.alarm.common.ResourceNotFoundException;
import jakarta.persistence.EntityManager;
import jakarta.persistence.criteria.Predicate;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Queries and lifecycle management for building assets and their normalised UTC telemetry readings.
 */
@Service
@Transactional(readOnly = true)
public class AssetService {

    private static final Logger log = LoggerFactory.getLogger(AssetService.class);

    private final AssetRepository assetRepository;
    private final ReadingRepository readingRepository;
    private final EntityManager entityManager;
    private final Clock clock;

    public AssetService(
            AssetRepository assetRepository,
            ReadingRepository readingRepository,
            EntityManager entityManager,
            Clock clock) {
        this.assetRepository = assetRepository;
        this.readingRepository = readingRepository;
        this.entityManager = entityManager;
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

    @Transactional
    public AssetSummary createAsset(CreateAssetRequest request) {
        String assetId = request.id().trim();
        String assetName = request.name().trim();

        Long existingCount = entityManager.createQuery(
                        "SELECT COUNT(a) FROM Asset a WHERE LOWER(a.id) = LOWER(:id)", Long.class)
                .setParameter("id", assetId)
                .getSingleResult();
        if (existingCount > 0) {
            throw new InvalidStateTransitionException("Asset ID '" + assetId + "' already exists");
        }

        Room room = requireRoomWithHierarchy(request.roomId());
        String resolvedDeviceType = resolveDeviceType(request.assetType(), request.deviceType());

        Asset asset = new Asset(
                assetId,
                room,
                request.assetType(),
                resolvedDeviceType,
                assetName,
                Instant.now(clock));
        Asset saved = assetRepository.saveAndFlush(asset);

        log.info("Asset created: id={} type={} deviceType={} location='{}'",
                saved.getId(), saved.getAssetType(), saved.getDeviceType(), saved.getFullLocation());
        return AssetSummary.from(saved);
    }

    @Transactional
    public AssetSummary updateAsset(String assetId, UpdateAssetRequest request) {
        Asset asset = assetRepository.findWithLocationById(assetId)
                .orElseThrow(() -> new ResourceNotFoundException("Asset not found: " + assetId));

        Room targetRoom = asset.getRoom();
        if (request.roomId() != null && !request.roomId().equals(targetRoom.getId())) {
            targetRoom = requireRoomWithHierarchy(request.roomId());
        }

        asset.update(request.name().trim(), targetRoom);
        assetRepository.flush();

        log.info("Asset updated: id={} name='{}' location='{}'",
                asset.getId(), asset.getName(), asset.getFullLocation());
        return AssetSummary.from(asset);
    }

    @Transactional
    public void deleteAsset(String assetId, boolean force) {
        requireAssetExists(assetId);
        boolean hasDependents = hasDependentRecords(assetId);
        if (hasDependents && !force) {
            throw new InvalidStateTransitionException(
                    "Asset '" + assetId + "' has existing readings, alarms, or work orders. "
                            + "Confirm cascade deletion with force=true.");
        }
        deleteAssetsByIds(List.of(assetId));
        entityManager.flush();
        entityManager.clear();

        log.info("Asset deleted: id={} force={}", assetId, force);
    }

    /**
     * Deletes assets and all FK-dependent history, work orders, alarms, and readings in dependency order.
     */
    @Transactional
    public void deleteAssetsByIds(List<String> assetIds) {
        if (assetIds == null || assetIds.isEmpty()) {
            return;
        }
        entityManager.createQuery(
                        "DELETE FROM WorkOrderHistory h WHERE h.workOrder.id IN "
                                + "(SELECT w.id FROM WorkOrder w WHERE w.asset.id IN :assetIds "
                                + "OR w.alarm.id IN (SELECT al.id FROM Alarm al WHERE al.asset.id IN :assetIds))")
                .setParameter("assetIds", assetIds)
                .executeUpdate();
        entityManager.createQuery(
                        "DELETE FROM WorkOrder w WHERE w.asset.id IN :assetIds "
                                + "OR w.alarm.id IN (SELECT al.id FROM Alarm al WHERE al.asset.id IN :assetIds)")
                .setParameter("assetIds", assetIds)
                .executeUpdate();
        entityManager.createQuery("DELETE FROM Alarm a WHERE a.asset.id IN :assetIds")
                .setParameter("assetIds", assetIds)
                .executeUpdate();
        entityManager.createQuery("DELETE FROM Reading r WHERE r.asset.id IN :assetIds")
                .setParameter("assetIds", assetIds)
                .executeUpdate();
        entityManager.createQuery("DELETE FROM Asset a WHERE a.id IN :assetIds")
                .setParameter("assetIds", assetIds)
                .executeUpdate();
    }

    private Room requireRoomWithHierarchy(Long roomId) {
        return entityManager.createQuery(
                        "SELECT r FROM Room r JOIN FETCH r.floor f JOIN FETCH f.building WHERE r.id = :roomId",
                        Room.class)
                .setParameter("roomId", roomId)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Room not found: " + roomId));
    }

    private String resolveDeviceType(AssetType assetType, String rawDeviceType) {
        String expected = assetType.defaultDeviceType();
        if (rawDeviceType == null || rawDeviceType.isBlank()) {
            return expected;
        }
        String normalized = rawDeviceType.trim().toLowerCase(Locale.ROOT);
        if (!expected.equals(normalized)) {
            throw new InvalidPayloadException(
                    "Device type '" + rawDeviceType + "' does not match assetType " + assetType
                            + " (expected '" + expected + "')");
        }
        return expected;
    }

    private boolean hasDependentRecords(String assetId) {
        Long readings = entityManager.createQuery(
                        "SELECT COUNT(r) FROM Reading r WHERE r.asset.id = :id", Long.class)
                .setParameter("id", assetId)
                .getSingleResult();
        if (readings > 0) {
            return true;
        }
        Long alarms = entityManager.createQuery(
                        "SELECT COUNT(a) FROM Alarm a WHERE a.asset.id = :id", Long.class)
                .setParameter("id", assetId)
                .getSingleResult();
        if (alarms > 0) {
            return true;
        }
        Long workOrders = entityManager.createQuery(
                        "SELECT COUNT(w) FROM WorkOrder w WHERE w.asset.id = :id", Long.class)
                .setParameter("id", assetId)
                .getSingleResult();
        return workOrders > 0;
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
