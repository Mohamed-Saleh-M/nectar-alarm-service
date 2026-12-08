package com.nectar.alarm.asset;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface AssetRepository extends JpaRepository<Asset, String>, JpaSpecificationExecutor<Asset> {

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    List<Asset> findAllByOrderByIdAsc();

    @Override
    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    Page<Asset> findAll(Specification<Asset> spec, Pageable pageable);

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    Optional<Asset> findWithLocationById(String id);

    @EntityGraph(attributePaths = {"room", "room.floor", "room.floor.building"})
    List<Asset> findByAssetTypeOrderByIdAsc(AssetType assetType);
}
