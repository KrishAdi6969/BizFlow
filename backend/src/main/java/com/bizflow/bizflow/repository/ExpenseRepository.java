package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.dto.CategoryDto;
import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.enums.ExpenseCategory;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    java.util.Optional<Expense> findByIdAndBusinessIdAndCategory(Long id, Long businessId, ExpenseCategory category);

    @Query("""
            select e from Expense e
            where e.businessId = :businessId and e.category = :category
            order by e.expenseDate desc, e.id desc
            """)
    List<Expense> findNewest(@Param("businessId") Long businessId, @Param("category") ExpenseCategory category);

    @Query("""
            select e from Expense e
            where e.businessId = :businessId and e.category = :category
              and e.expenseDate between :start and :end
            order by e.expenseDate desc, e.id desc
            """)
    List<Expense> findDuring(@Param("businessId") Long businessId, @Param("category") ExpenseCategory category,
                             @Param("start") LocalDate start, @Param("end") LocalDate end);

    @Query("SELECT DISTINCT e.expenseDate FROM Expense e WHERE e.businessId = :businessId")
    List<LocalDate> findDistinctExpenseDatesByBusinessId(@Param("businessId") Long businessId);

    @Query("SELECT new com.bizflow.bizflow.dto.CategoryDto(e.category, SUM(e.amount)) FROM Expense e where e.businessId = :businessId and e.expenseDate >= :startDate and e.expenseDate <= :endDate GROUP BY e.category")
    List<CategoryDto> getHistoryDetails(@Param("businessId") Long businessId, @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);
}
