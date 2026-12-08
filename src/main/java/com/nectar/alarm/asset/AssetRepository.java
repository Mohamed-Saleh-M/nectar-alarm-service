package com.nectar.alarm.asset;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AssetRepository extends JpaRepository<Asset, String> {

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    List<Asset> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    @Query("""
            SELECT a FROM Asset a
            WHERE (:building IS NULL OR LOWER(a.room.floor.building.name) = LOWER(:building))
            ORDER BY a.room.floor.floorNumber ASC, a.room.name ASC, a.id ASC
            """)
    Page<Asset> findByBuildingPaged(@Param("building") String building, Pageable pageable);

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    Optional<Asset> findWithLocationById(String id);

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    List<Asset> findByAssetTypeOrderByIdAsc(AssetType assetType);
}
