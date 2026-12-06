package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.InventoryExpenseOption;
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

    @Query("""
        SELECT new com.bizflow.bizflow.dto.InventoryExpenseOption(i.id, i.name, i.quantity)
        FROM Inventory i WHERE i.businessId = :businessId
        ORDER BY i.name, i.id
        """)
    List<InventoryExpenseOption> findExpenseOptions(@Param("businessId") Long businessId);

    @Query("""
        SELECT new com.bizflow.bizflow.dto.InventoryExpenseOption(i.id, i.name, i.quantity)
        FROM Inventory i WHERE i.id = :id AND i.businessId = :businessId
        """)
    Optional<InventoryExpenseOption> findExpenseOption(
            @Param("id") Long id, @Param("businessId") Long businessId);

    Optional<Inventory> findByIdAndBusinessId(Long id, Long businessId);

    /** Row-locks the item so concurrent stock movements apply one after another instead of overwriting each other. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT i FROM Inventory i WHERE i.id = :id AND i.businessId = :businessId")
    Optional<Inventory> findForUpdate(@Param("id") Long id, @Param("businessId") Long businessId);

    record ItemIdentity(String name, String sku, String unit) {}

    /** An item is identified by its name, pack size (SKU) and unit within a business. */
    @Query("""
        SELECT CASE WHEN COUNT(i) > 0 THEN true ELSE false END
        FROM Inventory i
        WHERE i.businessId IS NOT DISTINCT FROM :businessId
          AND UPPER(i.name) IS NOT DISTINCT FROM UPPER(:#{#identity.name()})
          AND i.sku IS NOT DISTINCT FROM :#{#identity.sku()}
          AND UPPER(i.unit) IS NOT DISTINCT FROM UPPER(:#{#identity.unit()})
          AND (:excludedId IS NULL OR i.id <> :excludedId)
        """)
    boolean existsMatchingIdentity(@Param("businessId") Long businessId,
                                   @Param("identity") ItemIdentity identity,
                                   @Param("excludedId") Long excludedId);

    /** Every item of the business, alphabetical. */
    List<Inventory> findByBusinessIdOrderByNameAsc(Long businessId);
}