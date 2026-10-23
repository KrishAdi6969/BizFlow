package com.bizflow.bizflow.repository;

import com.bizflow.bizflow.entity.Expense;
import com.bizflow.bizflow.entity.ExpenseCategory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    List<Expense> findByBusinessIdAndCategoryOrderByExpenseDateDescIdDesc(Long businessId, ExpenseCategory category);

    List<Expense> findByBusinessIdAndCategoryAndExpenseDateBetweenOrderByExpenseDateDescIdDesc(
            Long businessId, ExpenseCategory category, LocalDate start, LocalDate end);
}
