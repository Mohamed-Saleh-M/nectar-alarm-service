package com.nectar.alarm.asset;

import com.nectar.alarm.common.InvalidPayloadException;
import com.nectar.alarm.common.InvalidStateTransitionException;
import com.nectar.alarm.common.PagedResponse;
import com.nectar.alarm.common.ResourceNotFoundException;
import com.nectar.alarm.rules.Alarm;
import com.nectar.alarm.rules.AlarmPriority;
import com.nectar.alarm.rules.AlarmRepository;
import com.nectar.alarm.rules.AlarmStatus;
import com.nectar.alarm.workorder.WorkOrder;
import com.nectar.alarm.workorder.WorkOrderRepository;
import com.nectar.alarm.workorder.WorkOrderStatus;
import jakarta.persistence.EntityManager;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Aggregates and manages the Building -> Floor -> Room -> Asset hierarchy.
 */
@Service
@Transactional(readOnly = true)
public class FacilityService {

    private static final Logger log = LoggerFactory.getLogger(FacilityService.class);

    private final AssetRepository assetRepository;
    private final AssetService assetService;
    private final AlarmRepository alarmRepository;
    private final WorkOrderRepository workOrderRepository;
    private final EntityManager entityManager;

    public FacilityService(
            AssetRepository assetRepository,
            AssetService assetService,
            AlarmRepository alarmRepository,
            WorkOrderRepository workOrderRepository,
            EntityManager entityManager) {
        this.assetRepository = assetRepository;
        this.assetService = assetService;
        this.alarmRepository = alarmRepository;
        this.workOrderRepository = workOrderRepository;
        this.entityManager = entityManager;
    }

    public List<FacilitySummary> listFacilities() {
        List<Building> buildings = entityManager.createQuery(
                "SELECT b FROM Building b ORDER BY b.id ASC",
                Building.class).getResultList();
        List<Floor> floors = entityManager.createQuery(
                "SELECT f FROM Floor f JOIN FETCH f.building",
                Floor.class).getResultList();
        List<Room> rooms = entityManager.createQuery(
                "SELECT r FROM Room r JOIN FETCH r.floor JOIN FETCH r.floor.building",
                Room.class).getResultList();
        List<Asset> assets = assetRepository.findAllByOrderByIdAsc();

        Map<Long, BuildingAccumulator> byBuilding = new LinkedHashMap<>();
        for (Building b : buildings) {
            byBuilding.put(b.getId(), new BuildingAccumulator(b.getId(), b.getName()));
        }
        for (Floor floor : floors) {
            BuildingAccumulator acc = byBuilding.get(floor.getBuilding().getId());
            if (acc != null) {
                acc.floorIds.add(floor.getId());
            }
        }
        for (Room room : rooms) {
            BuildingAccumulator acc = byBuilding.get(room.getFloor().getBuilding().getId());
            if (acc != null) {
                acc.roomIds.add(room.getId());
            }
        }

        Map<String, Long> assetBuildingIds = new HashMap<>();
        for (Asset asset : assets) {
            Building building = asset.getRoom().getFloor().getBuilding();
            assetBuildingIds.put(asset.getId(), building.getId());
            BuildingAccumulator acc = byBuilding.get(building.getId());
            if (acc != null) {
                acc.assetCount++;
            }
        }

        for (Alarm alarm : alarmRepository.findByStatusOrderByRaisedAtDescIdDesc(AlarmStatus.ACTIVE)) {
            String assetId = alarm.getAsset().getId();
            Long buildingId = assetBuildingIds.get(assetId);
            if (buildingId != null && byBuilding.containsKey(buildingId)) {
                BuildingAccumulator acc = byBuilding.get(buildingId);
                acc.activeAlarms++;
                acc.alarmingAssetIds.add(assetId);
                if (alarm.getPriority() == AlarmPriority.CRITICAL) {
                    acc.criticalAlarms++;
                } else if (alarm.getPriority() == AlarmPriority.HIGH) {
                    acc.highAlarms++;
                }
            }
        }

        for (WorkOrder wo : workOrderRepository.findAllByOrderByCreatedAtDescIdDesc()) {
            Long buildingId = assetBuildingIds.get(wo.getAsset().getId());
            if (buildingId == null || !byBuilding.containsKey(buildingId)) {
                continue;
            }
            BuildingAccumulator acc = byBuilding.get(buildingId);
            if (wo.getStatus() == WorkOrderStatus.OPEN || wo.getStatus() == WorkOrderStatus.ASSIGNED) {
                acc.openWorkOrders++;
            } else if (wo.getStatus() == WorkOrderStatus.IN_PROGRESS) {
                acc.inProgressWorkOrders++;
            }
        }

        return byBuilding.values().stream()
                .map(BuildingAccumulator::toSummary)
                .toList();
    }

    @Transactional
    public FacilitySummary createBuilding(CreateBuildingRequest request) {
        String name = request.name().trim();
        ensureUniqueBuildingName(name, null);

        Building building = new Building(name);
        entityManager.persist(building);
        entityManager.flush();

        log.info("Facility created: id={} name='{}'", building.getId(), name);
        return new FacilitySummary(building.getId(), building.getName(), 0, 0, 0, 0, 0, 0, 0, 0, 0);
    }

    @Transactional
    public FacilitySummary updateBuilding(Long buildingId, UpdateBuildingRequest request) {
        Building building = requireBuilding(buildingId);
        String newName = request.name().trim();
        ensureUniqueBuildingName(newName, buildingId);

        building.rename(newName);
        entityManager.flush();

        log.info("Facility renamed: id={} name='{}'", buildingId, newName);
        return listFacilities().stream()
                .filter(f -> f.id().equals(buildingId))
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Facility not found: " + buildingId));
    }

    @Transactional
    public void deleteBuilding(Long buildingId, boolean force) {
        Building building = requireBuilding(buildingId);
        List<Long> floorIds = entityManager.createQuery(
                        "SELECT f.id FROM Floor f WHERE f.building.id = :buildingId", Long.class)
                .setParameter("buildingId", buildingId)
                .getResultList();
        List<String> assetIds = entityManager.createQuery(
                        "SELECT a.id FROM Asset a WHERE a.room.floor.building.id = :buildingId", String.class)
                .setParameter("buildingId", buildingId)
                .getResultList();

        if ((!floorIds.isEmpty() || !assetIds.isEmpty()) && !force) {
            throw new InvalidStateTransitionException(
                    "Facility '" + building.getName() + "' contains " + floorIds.size()
                            + " floor(s) and " + assetIds.size()
                            + " asset(s). Confirm cascade deletion to remove this facility and all its data.");
        }

        assetService.deleteAssetsByIds(assetIds);
        if (!floorIds.isEmpty()) {
            entityManager.createQuery("DELETE FROM Room r WHERE r.floor.id IN :floorIds")
                    .setParameter("floorIds", floorIds)
                    .executeUpdate();
            entityManager.createQuery("DELETE FROM Floor f WHERE f.building.id = :buildingId")
                    .setParameter("buildingId", buildingId)
                    .executeUpdate();
        }
        entityManager.createQuery("DELETE FROM Building b WHERE b.id = :buildingId")
                .setParameter("buildingId", buildingId)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        log.info("Facility deleted: id={} name='{}' deletedFloors={} deletedAssets={}",
                buildingId, building.getName(), floorIds.size(), assetIds.size());
    }

    private Building requireBuilding(Long buildingId) {
        Building building = entityManager.find(Building.class, buildingId);
        if (building == null) {
            throw new ResourceNotFoundException("Facility not found: " + buildingId);
        }
        return building;
    }

    private void ensureUniqueBuildingName(String name, Long excludeId) {
        List<Building> matches = entityManager.createQuery(
                        "SELECT b FROM Building b WHERE LOWER(b.name) = LOWER(:name)",
                        Building.class)
                .setParameter("name", name)
                .getResultList();
        boolean conflict = matches.stream().anyMatch(b -> excludeId == null || !b.getId().equals(excludeId));
        if (conflict) {
            throw new InvalidStateTransitionException("Facility '" + name + "' already exists");
        }
    }

    public PagedResponse<FloorSummary> listFloors(String buildingName, int page, int size) {
        String filter = (buildingName == null || buildingName.isBlank()) ? null : buildingName.trim();
        List<Floor> floors = entityManager.createQuery(
                "SELECT f FROM Floor f JOIN FETCH f.building ORDER BY f.floorNumber ASC, f.id ASC",
                Floor.class).getResultList();
        List<Room> rooms = entityManager.createQuery(
                "SELECT r FROM Room r JOIN FETCH r.floor",
                Room.class).getResultList();
        List<Asset> assets = assetRepository.findAllByOrderByIdAsc();

        Map<Long, Integer> roomCountsByFloor = new HashMap<>();
        for (Room room : rooms) {
            roomCountsByFloor.merge(room.getFloor().getId(), 1, Integer::sum);
        }

        Map<Long, Integer> assetCountsByFloor = new HashMap<>();
        for (Asset asset : assets) {
            assetCountsByFloor.merge(asset.getRoom().getFloor().getId(), 1, Integer::sum);
        }

        List<FloorSummary> matchingFloors = floors.stream()
                .filter(f -> filter == null || f.getBuilding().getName().equalsIgnoreCase(filter))
                .map(f -> new FloorSummary(
                        f.getId(),
                        f.getName(),
                        f.getFloorNumber(),
                        f.getBuilding().getName(),
                        roomCountsByFloor.getOrDefault(f.getId(), 0),
                        assetCountsByFloor.getOrDefault(f.getId(), 0)))
                .toList();

        return PagedResponse.slice(matchingFloors, page, size);
    }

    @Transactional
    public FloorSummary createFloor(CreateFloorRequest request) {
        String buildingName = request.building().trim();
        Building building = entityManager.createQuery(
                        "SELECT b FROM Building b WHERE LOWER(b.name) = LOWER(:name)",
                        Building.class)
                .setParameter("name", buildingName)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Building not found: " + buildingName));

        String floorName = request.name().trim();
        List<Floor> existingFloors = entityManager.createQuery(
                        "SELECT f FROM Floor f WHERE f.building.id = :buildingId ORDER BY f.floorNumber ASC, f.id ASC",
                        Floor.class)
                .setParameter("buildingId", building.getId())
                .getResultList();

        boolean duplicateName = existingFloors.stream()
                .anyMatch(f -> f.getName().equalsIgnoreCase(floorName));
        if (duplicateName) {
            throw new InvalidStateTransitionException(
                    "Floor '" + floorName + "' already exists in " + building.getName());
        }

        int resolvedFloorNumber = resolveFloorNumber(request.floorNumber(), existingFloors, building.getName());
        List<String> normalizedRooms = validateAndDeduplicateRooms(request.rooms());

        Floor floor = new Floor(building, floorName, resolvedFloorNumber);
        entityManager.persist(floor);
        entityManager.flush();

        for (String roomName : normalizedRooms) {
            entityManager.persist(new Room(floor, roomName));
        }
        entityManager.flush();

        log.info("Floor created: id={} building='{}' name='{}' floorNumber={} rooms={}",
                floor.getId(), building.getName(), floor.getName(), floor.getFloorNumber(), normalizedRooms.size());

        return new FloorSummary(
                floor.getId(),
                floor.getName(),
                floor.getFloorNumber(),
                building.getName(),
                normalizedRooms.size(),
                0);
    }

    public List<RoomSummary> listFloorRooms(Long floorId) {
        Floor floor = requireFloor(floorId);
        List<Room> rooms = entityManager.createQuery(
                        "SELECT r FROM Room r WHERE r.floor.id = :floorId ORDER BY r.name ASC, r.id ASC",
                        Room.class)
                .setParameter("floorId", floor.getId())
                .getResultList();

        Map<Long, Integer> assetCountsByRoom = new HashMap<>();
        for (Asset asset : assetRepository.findAllByOrderByIdAsc()) {
            if (asset.getRoom().getFloor().getId().equals(floor.getId())) {
                assetCountsByRoom.merge(asset.getRoom().getId(), 1, Integer::sum);
            }
        }

        return rooms.stream()
                .map(r -> new RoomSummary(r.getId(), r.getName(), assetCountsByRoom.getOrDefault(r.getId(), 0)))
                .toList();
    }

    @Transactional
    public RoomSummary createRoom(Long floorId, CreateRoomRequest request) {
        Floor floor = requireFloor(floorId);
        String roomName = request.name().trim();

        List<Room> existingRooms = entityManager.createQuery(
                        "SELECT r FROM Room r WHERE r.floor.id = :floorId",
                        Room.class)
                .setParameter("floorId", floor.getId())
                .getResultList();
        boolean duplicate = existingRooms.stream()
                .anyMatch(r -> r.getName().equalsIgnoreCase(roomName));
        if (duplicate) {
            throw new InvalidStateTransitionException(
                    "Room '" + roomName + "' already exists on " + floor.getName());
        }

        Room room = new Room(floor, roomName);
        entityManager.persist(room);
        entityManager.flush();

        log.info("Room created: id={} floorId={} floor='{}' name='{}'",
                room.getId(), floor.getId(), floor.getName(), room.getName());

        return new RoomSummary(room.getId(), room.getName(), 0);
    }

    @Transactional
    public FloorSummary updateFloor(Long floorId, UpdateFloorRequest request) {
        Floor floor = entityManager.createQuery(
                        "SELECT f FROM Floor f JOIN FETCH f.building WHERE f.id = :id",
                        Floor.class)
                .setParameter("id", floorId)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException("Floor not found: " + floorId));

        String newName = request.name().trim();
        int newNumber = request.floorNumber() != null ? request.floorNumber() : floor.getFloorNumber();

        List<Floor> buildingFloors = entityManager.createQuery(
                        "SELECT f FROM Floor f WHERE f.building.id = :buildingId",
                        Floor.class)
                .setParameter("buildingId", floor.getBuilding().getId())
                .getResultList();

        boolean duplicateName = buildingFloors.stream()
                .anyMatch(f -> !f.getId().equals(floorId) && f.getName().equalsIgnoreCase(newName));
        if (duplicateName) {
            throw new InvalidStateTransitionException(
                    "Floor '" + newName + "' already exists in " + floor.getBuilding().getName());
        }

        boolean duplicateNumber = buildingFloors.stream()
                .anyMatch(f -> !f.getId().equals(floorId) && f.getFloorNumber() == newNumber);
        if (duplicateNumber) {
            throw new InvalidStateTransitionException(
                    "Floor number " + newNumber + " already exists in " + floor.getBuilding().getName());
        }

        floor.update(newName, newNumber);
        entityManager.flush();

        int roomCount = entityManager.createQuery(
                        "SELECT COUNT(r) FROM Room r WHERE r.floor.id = :floorId", Long.class)
                .setParameter("floorId", floorId)
                .getSingleResult()
                .intValue();
        int assetCount = entityManager.createQuery(
                        "SELECT COUNT(a) FROM Asset a WHERE a.room.floor.id = :floorId", Long.class)
                .setParameter("floorId", floorId)
                .getSingleResult()
                .intValue();

        log.info("Floor updated: id={} name='{}' floorNumber={}", floorId, newName, newNumber);
        return new FloorSummary(
                floor.getId(),
                floor.getName(),
                floor.getFloorNumber(),
                floor.getBuilding().getName(),
                roomCount,
                assetCount);
    }

    @Transactional
    public void deleteFloor(Long floorId, boolean force) {
        Floor floor = requireFloor(floorId);
        List<String> assetIds = entityManager.createQuery(
                        "SELECT a.id FROM Asset a WHERE a.room.floor.id = :floorId", String.class)
                .setParameter("floorId", floorId)
                .getResultList();

        if (!assetIds.isEmpty() && !force) {
            throw new InvalidStateTransitionException(
                    "Floor '" + floor.getName() + "' contains " + assetIds.size()
                            + " asset(s). Confirm cascade deletion to delete this floor and all its assets.");
        }

        assetService.deleteAssetsByIds(assetIds);
        entityManager.createQuery("DELETE FROM Room r WHERE r.floor.id = :floorId")
                .setParameter("floorId", floorId)
                .executeUpdate();
        entityManager.createQuery("DELETE FROM Floor f WHERE f.id = :floorId")
                .setParameter("floorId", floorId)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        log.info("Floor deleted: id={} name='{}' deletedAssets={}", floorId, floor.getName(), assetIds.size());
    }

    @Transactional
    public RoomSummary updateRoom(Long floorId, Long roomId, UpdateRoomRequest request) {
        Room room = requireRoomOnFloor(floorId, roomId);
        String newName = request.name().trim();

        List<Room> floorRooms = entityManager.createQuery(
                        "SELECT r FROM Room r WHERE r.floor.id = :floorId", Room.class)
                .setParameter("floorId", floorId)
                .getResultList();
        boolean duplicate = floorRooms.stream()
                .anyMatch(r -> !r.getId().equals(roomId) && r.getName().equalsIgnoreCase(newName));
        if (duplicate) {
            throw new InvalidStateTransitionException(
                    "Room '" + newName + "' already exists on " + room.getFloor().getName());
        }

        room.rename(newName);
        entityManager.flush();

        int assetCount = entityManager.createQuery(
                        "SELECT COUNT(a) FROM Asset a WHERE a.room.id = :roomId", Long.class)
                .setParameter("roomId", roomId)
                .getSingleResult()
                .intValue();

        log.info("Room renamed: id={} floorId={} name='{}'", roomId, floorId, newName);
        return new RoomSummary(room.getId(), room.getName(), assetCount);
    }

    @Transactional
    public void deleteRoom(Long floorId, Long roomId, boolean force) {
        Room room = requireRoomOnFloor(floorId, roomId);
        List<String> assetIds = entityManager.createQuery(
                        "SELECT a.id FROM Asset a WHERE a.room.id = :roomId", String.class)
                .setParameter("roomId", roomId)
                .getResultList();

        if (!assetIds.isEmpty() && !force) {
            throw new InvalidStateTransitionException(
                    "Room '" + room.getName() + "' contains " + assetIds.size()
                            + " asset(s). Confirm cascade deletion to delete this room and all its assets.");
        }

        assetService.deleteAssetsByIds(assetIds);
        entityManager.createQuery("DELETE FROM Room r WHERE r.id = :roomId")
                .setParameter("roomId", roomId)
                .executeUpdate();
        entityManager.flush();
        entityManager.clear();

        log.info("Room deleted: id={} floorId={} name='{}' deletedAssets={}",
                roomId, floorId, room.getName(), assetIds.size());
    }

    private Room requireRoomOnFloor(Long floorId, Long roomId) {
        Room room = entityManager.createQuery(
                        "SELECT r FROM Room r JOIN FETCH r.floor WHERE r.id = :roomId AND r.floor.id = :floorId",
                        Room.class)
                .setParameter("roomId", roomId)
                .setParameter("floorId", floorId)
                .getResultStream()
                .findFirst()
                .orElseThrow(() -> new ResourceNotFoundException(
                        "Room " + roomId + " not found on floor " + floorId));
        return room;
    }

    private Floor requireFloor(Long floorId) {
        Floor floor = entityManager.find(Floor.class, floorId);
        if (floor == null) {
            throw new ResourceNotFoundException("Floor not found: " + floorId);
        }
        return floor;
    }

    private int resolveFloorNumber(Integer requested, List<Floor> existingFloors, String buildingName) {
        if (requested == null) {
            return existingFloors.stream()
                    .mapToInt(Floor::getFloorNumber)
                    .max()
                    .orElse(0) + 1;
        }
        boolean duplicateNumber = existingFloors.stream()
                .anyMatch(f -> f.getFloorNumber() == requested);
        if (duplicateNumber) {
            throw new InvalidStateTransitionException(
                    "Floor number " + requested + " already exists in " + buildingName);
        }
        return requested;
    }

    private List<String> validateAndDeduplicateRooms(List<String> rawRooms) {
        if (rawRooms == null || rawRooms.isEmpty()) {
            return List.of();
        }
        List<String> normalized = new ArrayList<>();
        Set<String> seen = new HashSet<>();
        for (String raw : rawRooms) {
            if (raw == null || raw.isBlank()) {
                throw new InvalidPayloadException("Room name must not be blank");
            }
            String trimmed = raw.trim();
            if (trimmed.length() > 120) {
                throw new InvalidPayloadException("Room name must be at most 120 characters");
            }
            String key = trimmed.toLowerCase(Locale.ROOT);
            if (!seen.add(key)) {
                throw new InvalidStateTransitionException("Duplicate room name '" + trimmed + "' in floor request");
            }
            normalized.add(trimmed);
        }
        return normalized;
    }

    private static final class BuildingAccumulator {
        private final Long id;
        private final String name;
        private final Set<Long> floorIds = new HashSet<>();
        private final Set<Long> roomIds = new HashSet<>();
        private final Set<String> alarmingAssetIds = new HashSet<>();
        private int assetCount;
        private long activeAlarms;
        private long criticalAlarms;
        private long highAlarms;
        private long openWorkOrders;
        private long inProgressWorkOrders;

        private BuildingAccumulator(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        private FacilitySummary toSummary() {
            int healthyAssets = Math.max(0, assetCount - alarmingAssetIds.size());
            return new FacilitySummary(
                    id,
                    name,
                    floorIds.size(),
                    roomIds.size(),
                    assetCount,
                    healthyAssets,
                    activeAlarms,
                    criticalAlarms,
                    highAlarms,
                    openWorkOrders,
                    inProgressWorkOrders);
        }
    }
}
