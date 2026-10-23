package com.bizflow.bizflow.dto;

import com.bizflow.bizflow.entity.ExpenseCategory;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class CategoryDto {

    private String category;
    private BigDecimal total;

    public CategoryDto(ExpenseCategory category, BigDecimal total){

        this.category = category.name();
        this.total = total;
    }

}