package com.nectar.alarm.rules;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface AlarmRepository extends JpaRepository<Alarm, Long> {

    Optional<Alarm> findByAssetIdAndRuleIdAndStatus(String assetId, Long ruleId, AlarmStatus status);

    @EntityGraph(attributePaths = {"asset", "asset.room", "asset.room.floor", "asset.room.floor.building", "rule"})
    List<Alarm> findByStatusOrderByRaisedAtDescIdDesc(AlarmStatus status);

    @EntityGraph(attributePaths = {"asset", "asset.room", "asset.room.floor", "asset.room.floor.building", "rule"})
    @Query("""
            SELECT a FROM Alarm a
            WHERE (:status IS NULL OR a.status = :status)
              AND (:building IS NULL OR LOWER(a.asset.room.floor.building.name) = LOWER(:building))
            ORDER BY a.raisedAt DESC, a.id DESC
            """)
    Page<Alarm> findFiltered(
            @Param("status") AlarmStatus status,
            @Param("building") String building,
            Pageable pageable);
}
