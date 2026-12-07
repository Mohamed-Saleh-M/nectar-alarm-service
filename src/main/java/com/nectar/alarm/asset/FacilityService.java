package com.nectar.alarm.asset;

import com.nectar.alarm.common.PagedResponse;
import com.nectar.alarm.rules.Alarm;
import com.nectar.alarm.rules.AlarmRepository;
import com.nectar.alarm.rules.AlarmStatus;
import com.nectar.alarm.workorder.WorkOrder;
import com.nectar.alarm.workorder.WorkOrderRepository;
import com.nectar.alarm.workorder.WorkOrderStatus;
import jakarta.persistence.EntityManager;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Aggregates building and floor hierarchy summaries with asset counts and live indicators.
 */
@Service
@Transactional(readOnly = true)
public class FacilityService {

    private final AssetRepository assetRepository;
    private final AlarmRepository alarmRepository;
    private final WorkOrderRepository workOrderRepository;
    private final EntityManager entityManager;

    public FacilityService(
            AssetRepository assetRepository,
            AlarmRepository alarmRepository,
            WorkOrderRepository workOrderRepository,
            EntityManager entityManager) {
        this.assetRepository = assetRepository;
        this.alarmRepository = alarmRepository;
        this.workOrderRepository = workOrderRepository;
        this.entityManager = entityManager;
    }

    public List<FacilitySummary> listFacilities() {
        List<Asset> assets = assetRepository.findAllByOrderByIdAsc();
        Map<Long, BuildingAccumulator> byBuilding = new LinkedHashMap<>();
        Map<String, Long> assetBuildingIds = new HashMap<>();

        for (Asset asset : assets) {
            Room room = asset.getRoom();
            Floor floor = room.getFloor();
            Building building = floor.getBuilding();
            assetBuildingIds.put(asset.getId(), building.getId());

            BuildingAccumulator acc = byBuilding.computeIfAbsent(
                    building.getId(),
                    id -> new BuildingAccumulator(building.getId(), building.getName()));
            acc.floorIds.add(floor.getId());
            acc.roomIds.add(room.getId());
            acc.assetCount++;
        }

        for (Alarm alarm : alarmRepository.findByStatusOrderByRaisedAtDescIdDesc(AlarmStatus.ACTIVE)) {
            Long buildingId = assetBuildingIds.get(alarm.getAsset().getId());
            if (buildingId != null && byBuilding.containsKey(buildingId)) {
                byBuilding.get(buildingId).activeAlarms++;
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

    private static final class BuildingAccumulator {
        private final Long id;
        private final String name;
        private final Set<Long> floorIds = new HashSet<>();
        private final Set<Long> roomIds = new HashSet<>();
        private int assetCount;
        private long activeAlarms;
        private long openWorkOrders;
        private long inProgressWorkOrders;

        private BuildingAccumulator(Long id, String name) {
            this.id = id;
            this.name = name;
        }

        private FacilitySummary toSummary() {
            return new FacilitySummary(
                    id,
                    name,
                    floorIds.size(),
                    roomIds.size(),
                    assetCount,
                    activeAlarms,
                    openWorkOrders,
                    inProgressWorkOrders);
        }
    }
}
