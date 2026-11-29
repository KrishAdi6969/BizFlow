package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.ItemOption;
import com.bizflow.bizflow.entity.Inventory;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;
import java.util.Optional;

public interface InventoryRepository extends JpaRepository<Inventory, Long> {

    @Query("""
        SELECT i FROM Inventory i
        WHERE i.businessId = :businessId
          AND (:q IS NULL
                OR LOWER(i.name) LIKE LOWER(CONCAT('%', :q, '%'))
                OR LOWER(i.sku)  LIKE LOWER(CONCAT('%', :q, '%')))
          AND (:categoryId IS NULL OR i.category.id = :categoryId)
          AND (:lowOnly = false OR i.quantity < i.minLevel)
        ORDER BY i.name
        """)
    List<Inventory> search(@Param("businessId") Long businessId,
                               @Param("q") String q,
                               @Param("lowOnly") boolean lowOnly,
                               @Param("categoryId") Long categoryId);

    /**
     * Picker options whose name contains {@code pattern} (already lower-cased and wrapped in %, with ! % _ escaped by !),
     * alphabetical, one slice at a time.
     */
    @Query("""
        SELECT new com.bizflow.bizflow.dto.ItemOption(i.id, i.name, i.sku, i.unit)
        FROM Inventory i
        WHERE i.businessId = :businessId
          AND LOWER(i.name) LIKE :pattern ESCAPE '!'
        ORDER BY i.name, i.id
        """)
    Slice<ItemOption> findOptions(@Param("businessId") Long businessId, @Param("pattern") String pattern,
                                 Pageable pageable);

    Optional<Inventory> findByIdAndBusinessId(Long id, Long businessId);

    /** Row-locks the item so concurrent stock movements apply one after another instead of overwriting each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.id = :id AND i.businessId = :businessId")
    Optional<Inventory> findForUpdate(@Param("id") Long id, @Param("businessId") Long businessId);

    // An item is identified by its name, pack size (SKU) and unit; the SKU alone repeats across items
    boolean existsByBusinessIdAndNameIgnoreCaseAndSkuAndUnitIgnoreCase(Long businessId, String name, String sku,
                                                                       String unit);

    boolean existsByBusinessIdAndNameIgnoreCaseAndSkuAndUnitIgnoreCaseAndIdNot(Long businessId, String name, String sku,
                                                                               String unit, Long id);

    /** Every item of the business, alphabetical. */
    List<Inventory> findByBusinessIdOrderByNameAsc(Long businessId);
}