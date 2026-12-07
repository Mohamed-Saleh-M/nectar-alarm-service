package com.nectar.alarm.asset;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AssetRepository extends JpaRepository<Asset, String> {

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    List<Asset> findAllByOrderByIdAsc();

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    Optional<Asset> findWithLocationById(String id);

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    List<Asset> findByAssetTypeOrderByIdAsc(AssetType assetType);
}
