package com.nectar.alarm.asset;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;

public interface ReadingRepository extends JpaRepository<Reading, Long> {

    List<Reading> findByAssetIdAndReadingTimestampBetweenOrderByReadingTimestampAscIdAsc(
            String assetId,
            Instant from,
            Instant to);

    List<Reading> findByAssetIdAndMetricOrderByReadingTimestampDescIdDesc(
            String assetId,
            String metric);

    @Query("""
            SELECT r FROM Reading r
            WHERE r.asset.id = :assetId
              AND r.id IN (
                  SELECT MAX(r2.id) FROM Reading r2
                  WHERE r2.asset.id = :assetId
                    AND r2.readingTimestamp = (
                        SELECT MAX(r3.readingTimestamp) FROM Reading r3
                        WHERE r3.asset.id = :assetId AND r3.metric = r2.metric
                    )
                  GROUP BY r2.metric
              )
            ORDER BY r.metric ASC
            """)
    List<Reading> findLatestPerMetric(@Param("assetId") String assetId);
}
