package com.nectar.alarm.rules;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

import java.util.List;
import java.util.Optional;

public interface AlarmRepository extends JpaRepository<Alarm, Long>, JpaSpecificationExecutor<Alarm> {

    Optional<Alarm> findByAssetIdAndRuleIdAndStatus(String assetId, Long ruleId, AlarmStatus status);

    @EntityGraph(attributePaths = {"asset", "asset.room", "asset.room.floor", "asset.room.floor.building", "rule"})
    List<Alarm> findByStatusOrderByRaisedAtDescIdDesc(AlarmStatus status);

    @Override
    @EntityGraph(attributePaths = {"asset", "asset.room", "asset.room.floor", "asset.room.floor.building", "rule"})
    Page<Alarm> findAll(Specification<Alarm> spec, Pageable pageable);
}
