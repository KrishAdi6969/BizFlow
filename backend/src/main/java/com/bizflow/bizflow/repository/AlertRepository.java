package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.Alert;
import com.bizflow.bizflow.enums.AlertCategory;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.sql.Timestamp;
import java.util.List;
import java.util.Optional;

@Repository
public interface AlertRepository extends JpaRepository<Alert, Long> {

    Optional<Alert> findByIdAndBusinessId(Long id, Long businessId);

    /**
     * Fetches business alerts newest-first alongside the requesting user's read status
     * in a single query to avoid per-row read lookups.
     */
    @Query("""
            select new com.bizflow.bizflow.repository.AlertWithReadState(
                a,
                case when ar.id.alertId is not null then true else false end
            )
            from Alert a
            left join AlertRead ar
                on ar.id.alertId = a.id and ar.id.userId = :userId
            where a.businessId = :businessId
            order by a.createdAt desc, a.id desc
            """)
    List<AlertWithReadState> findWithReadStateByBusinessId(
            @Param("businessId") Long businessId,
            @Param("userId") Long userId,
            Pageable pageable);

    /**
     * Fetches business alerts newest-first with optional date range, alert category,
     * and inventory product-type filters in a single query.
     */
    @Query("""
            select new com.bizflow.bizflow.repository.AlertWithReadState(
                a,
                case when ar.id.alertId is not null then true else false end
            )
            from Alert a
            left join AlertRead ar
                on ar.id.alertId = a.id and ar.id.userId = :#{#criteria.userId()}
            where a.businessId = :#{#criteria.businessId()}
              and (:#{#criteria.fromTs()} is null or a.createdAt >= :#{#criteria.fromTs()})
              and (:#{#criteria.toExclusiveTs()} is null or a.createdAt < :#{#criteria.toExclusiveTs()})
              and (:#{#criteria.category()} is null or a.category = :#{#criteria.category()})
              and (:#{#criteria.inventoryCategoryId()} is null or exists (
                  select 1 from Inventory i
                  where a.referenceType = 'INVENTORY_ITEM'
                    and a.referenceId = i.id
                    and i.category.id = :#{#criteria.inventoryCategoryId()}
              ))
            order by a.createdAt desc, a.id desc
            """)
    List<AlertWithReadState> findFilteredWithReadState(@Param("criteria") ReadCriteria criteria, Pageable pageable);

    record ReadCriteria(Long businessId, Long userId, Timestamp fromTs, Timestamp toExclusiveTs,
                        AlertCategory category, Long inventoryCategoryId) {
    }

    @Query("""
            select count(a)
            from Alert a
            left join AlertRead ar
                on ar.id.alertId = a.id and ar.id.userId = :userId
            where a.businessId = :businessId
              and ar.id.alertId is null
            """)
    long countUnreadByBusinessIdAndUserId(
            @Param("businessId") Long businessId,
            @Param("userId") Long userId);

    @Query("""
            select a.id
            from Alert a
            left join AlertRead ar
                on ar.id.alertId = a.id and ar.id.userId = :userId
            where a.businessId = :businessId
              and ar.id.alertId is null
            """)
    List<Long> findUnreadAlertIdsByBusinessIdAndUserId(
            @Param("businessId") Long businessId,
            @Param("userId") Long userId);
}
