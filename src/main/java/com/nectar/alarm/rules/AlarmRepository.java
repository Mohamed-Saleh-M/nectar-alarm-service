package com.nectar.alarm.rules;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface AlarmRepository extends JpaRepository<Alarm, Long> {

    Optional<Alarm> findByAssetIdAndRuleIdAndStatus(String assetId, Long ruleId, AlarmStatus status);

    @EntityGraph(attributePaths = {"asset", "asset.room", "asset.room.floor", "asset.room.floor.building", "rule"})
    List<Alarm> findAllByOrderByRaisedAtDescIdDesc();

    @EntityGraph(attributePaths = {"asset", "asset.room", "asset.room.floor", "asset.room.floor.building", "rule"})
    List<Alarm> findByStatusOrderByRaisedAtDescIdDesc(AlarmStatus status);
}
